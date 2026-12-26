use crate::cache::CacheNativo;
use crate::dns;
use crate::ip::RangosIp;
use crate::reglas::MotorReglas;
use std::ffi::CStr;
use std::os::raw::c_char;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::ptr;
use std::sync::{Mutex, MutexGuard, OnceLock};

type JniEnv = *mut *const std::ffi::c_void;
type JObject = *mut std::ffi::c_void;
type JString = *mut std::ffi::c_void;
type JByteArray = *mut std::ffi::c_void;
type JBoolean = u8;
type JInt = i32;
type JLong = i64;

const IDX_GET_STRING_UTF_CHARS: usize = 169;
const IDX_RELEASE_STRING_UTF_CHARS: usize = 170;
const IDX_GET_ARRAY_LENGTH: usize = 171;
const IDX_NEW_BYTE_ARRAY: usize = 176;
const IDX_GET_BYTE_ARRAY_REGION: usize = 200;
const IDX_SET_BYTE_ARRAY_REGION: usize = 208;

type GetStringUtfChars = unsafe extern "system" fn(JniEnv, JString, *mut JBoolean) -> *const c_char;
type ReleaseStringUtfChars = unsafe extern "system" fn(JniEnv, JString, *const c_char);
type GetArrayLength = unsafe extern "system" fn(JniEnv, JByteArray) -> JInt;
type NewByteArray = unsafe extern "system" fn(JniEnv, JInt) -> JByteArray;
type GetByteArrayRegion = unsafe extern "system" fn(JniEnv, JByteArray, JInt, JInt, *mut i8);
type SetByteArrayRegion = unsafe extern "system" fn(JniEnv, JByteArray, JInt, JInt, *const i8);

static MOTOR: OnceLock<Mutex<MotorReglas>> = OnceLock::new();
static RANGOS: OnceLock<Mutex<RangosIp>> = OnceLock::new();
static CACHE: OnceLock<Mutex<CacheNativo>> = OnceLock::new();

fn motor() -> &'static Mutex<MotorReglas> {
    MOTOR.get_or_init(|| Mutex::new(MotorReglas::nuevo()))
}

fn rangos() -> &'static Mutex<RangosIp> {
    RANGOS.get_or_init(|| Mutex::new(RangosIp::nuevo()))
}

fn cache() -> &'static Mutex<CacheNativo> {
    CACHE.get_or_init(|| Mutex::new(CacheNativo::nuevo()))
}

fn bloquear<T>(m: &Mutex<T>) -> MutexGuard<'_, T> {
    m.lock().unwrap_or_else(|e| e.into_inner())
}

fn seguro<T>(defecto: T, f: impl FnOnce() -> T) -> T {
    match catch_unwind(AssertUnwindSafe(f)) {
        Ok(v) => v,
        Err(_) => defecto,
    }
}

fn a_booleano(valor: bool) -> JBoolean {
    if valor { 1 } else { 0 }
}

unsafe fn funcion(env: JniEnv, indice: usize) -> *const std::ffi::c_void {
    let tabla = *env;
    *(tabla as *const *const std::ffi::c_void).add(indice)
}

unsafe fn leer_string(env: JniEnv, s: JString) -> Option<String> {
    if env.is_null() || s.is_null() {
        return None;
    }
    let obtener: GetStringUtfChars = std::mem::transmute(funcion(env, IDX_GET_STRING_UTF_CHARS));
    let mut es_copia: JBoolean = 0;
    let puntero = obtener(env, s, &mut es_copia as *mut JBoolean);
    if puntero.is_null() {
        return None;
    }
    let texto = CStr::from_ptr(puntero).to_string_lossy().into_owned();
    let liberar: ReleaseStringUtfChars =
        std::mem::transmute(funcion(env, IDX_RELEASE_STRING_UTF_CHARS));
    liberar(env, s, puntero);
    Some(texto)
}

unsafe fn leer_region(
    env: JniEnv,
    arr: JByteArray,
    inicio: JInt,
    longitud: JInt,
) -> Option<Vec<u8>> {
    if env.is_null() || arr.is_null() || inicio < 0 || longitud < 0 {
        return None;
    }
    let largo: GetArrayLength = std::mem::transmute(funcion(env, IDX_GET_ARRAY_LENGTH));
    let total = largo(env, arr);
    if total < 0 || (inicio as i64) + (longitud as i64) > total as i64 {
        return None;
    }
    let mut buf = vec![0u8; longitud as usize];
    if longitud > 0 {
        let region: GetByteArrayRegion =
            std::mem::transmute(funcion(env, IDX_GET_BYTE_ARRAY_REGION));
        region(env, arr, inicio, longitud, buf.as_mut_ptr() as *mut i8);
    }
    Some(buf)
}

unsafe fn leer_byte_array(env: JniEnv, arr: JByteArray) -> Option<Vec<u8>> {
    if env.is_null() || arr.is_null() {
        return None;
    }
    let largo: GetArrayLength = std::mem::transmute(funcion(env, IDX_GET_ARRAY_LENGTH));
    let total = largo(env, arr);
    if total < 0 {
        return None;
    }
    leer_region(env, arr, 0, total)
}

unsafe fn crear_byte_array(env: JniEnv, datos: &[u8]) -> JByteArray {
    if env.is_null() {
        return ptr::null_mut();
    }
    let crear: NewByteArray = std::mem::transmute(funcion(env, IDX_NEW_BYTE_ARRAY));
    let arreglo = crear(env, datos.len() as JInt);
    if arreglo.is_null() {
        return ptr::null_mut();
    }
    if !datos.is_empty() {
        let copiar: SetByteArrayRegion =
            std::mem::transmute(funcion(env, IDX_SET_BYTE_ARRAY_REGION));
        copiar(env, arreglo, 0, datos.len() as JInt, datos.as_ptr() as *const i8);
    }
    arreglo
}

fn byte_array_o_nulo(env: JniEnv, datos: Option<Vec<u8>>) -> JByteArray {
    match datos {
        Some(d) => unsafe { crear_byte_array(env, &d) },
        None => ptr::null_mut(),
    }
}

fn u16_de_jint(valor: JInt) -> u16 {
    (valor as u32 & 0xFFFF) as u16
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCargarDominios(
    env: JniEnv,
    _obj: JObject,
    dominios: JString,
    excepciones: JString,
) -> JBoolean {
    seguro(0, || {
        let dominios = match leer_string(env, dominios) {
            Some(v) => v,
            None => return 0,
        };
        let excepciones = match leer_string(env, excepciones) {
            Some(v) => v,
            None => return 0,
        };
        let mut motor = bloquear(motor());
        motor.cargar_dominios(&dominios, &excepciones);
        1
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaActualizarUsuario(
    env: JniEnv,
    _obj: JObject,
    blanca: JString,
    negra: JString,
) -> JBoolean {
    seguro(0, || {
        let blanca = match leer_string(env, blanca) {
            Some(v) => v,
            None => return 0,
        };
        let negra = match leer_string(env, negra) {
            Some(v) => v,
            None => return 0,
        };
        let mut motor = bloquear(motor());
        motor.actualizar_usuario(&blanca, &negra);
        1
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaEstaBloqueado(
    env: JniEnv,
    _obj: JObject,
    host: JString,
) -> JBoolean {
    seguro(0, || {
        let host = match leer_string(env, host) {
            Some(v) => v,
            None => return 0,
        };
        let mut motor = bloquear(motor());
        a_booleano(motor.esta_bloqueado(&host))
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaLeerConsulta(
    env: JniEnv,
    _obj: JObject,
    datos: JByteArray,
) -> JByteArray {
    seguro(ptr::null_mut(), || {
        let datos = match leer_byte_array(env, datos) {
            Some(v) => v,
            None => return ptr::null_mut(),
        };
        match dns::leer_consulta(&datos) {
            Some(consulta) => {
                let descriptor = dns::descriptor_consulta(&consulta);
                crear_byte_array(env, &descriptor)
            }
            None => ptr::null_mut(),
        }
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaRespuestaBloqueada(
    env: JniEnv,
    _obj: JObject,
    id: JInt,
    flags: JInt,
    tipo: JInt,
    clase: JInt,
    pregunta: JByteArray,
) -> JByteArray {
    seguro(ptr::null_mut(), || {
        let pregunta = match leer_byte_array(env, pregunta) {
            Some(v) => v,
            None => return ptr::null_mut(),
        };
        let respuesta = dns::respuesta_bloqueada(
            u16_de_jint(id),
            u16_de_jint(flags),
            u16_de_jint(tipo),
            u16_de_jint(clase),
            &pregunta,
        );
        crear_byte_array(env, &respuesta)
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaRespuestaError(
    env: JniEnv,
    _obj: JObject,
    id: JInt,
    flags: JInt,
    pregunta: JByteArray,
) -> JByteArray {
    seguro(ptr::null_mut(), || {
        let pregunta = match leer_byte_array(env, pregunta) {
            Some(v) => v,
            None => return ptr::null_mut(),
        };
        let respuesta = dns::respuesta_error(u16_de_jint(id), u16_de_jint(flags), &pregunta);
        crear_byte_array(env, &respuesta)
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaRespuestaTruncada(
    env: JniEnv,
    _obj: JObject,
    respuesta: JByteArray,
) -> JBoolean {
    seguro(0, || {
        let respuesta = match leer_byte_array(env, respuesta) {
            Some(v) => v,
            None => return 0,
        };
        a_booleano(dns::respuesta_truncada(&respuesta))
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaTtlMinimo(
    env: JniEnv,
    _obj: JObject,
    respuesta: JByteArray,
) -> JInt {
    seguro(0, || {
        let respuesta = match leer_byte_array(env, respuesta) {
            Some(v) => v,
            None => return 0,
        };
        dns::ttl_minimo(&respuesta)
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaConId(
    env: JniEnv,
    _obj: JObject,
    respuesta: JByteArray,
    id: JInt,
) -> JByteArray {
    seguro(ptr::null_mut(), || {
        let respuesta = match leer_byte_array(env, respuesta) {
            Some(v) => v,
            None => return ptr::null_mut(),
        };
        let salida = dns::con_id(&respuesta, u16_de_jint(id));
        crear_byte_array(env, &salida)
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCargarRangosIp(
    env: JniEnv,
    _obj: JObject,
    datos: JByteArray,
) -> JBoolean {
    seguro(0, || {
        let datos = match leer_byte_array(env, datos) {
            Some(v) => v,
            None => return 0,
        };
        let mut rangos = bloquear(rangos());
        match rangos.cargar_serializado(&datos) {
            Some(()) => 1,
            None => 0,
        }
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCoincidirIp(
    env: JniEnv,
    _obj: JObject,
    paquete: JByteArray,
    inicio: JInt,
    longitud: JInt,
) -> JBoolean {
    seguro(0, || {
        if inicio < 0 || longitud <= 0 || longitud > 16 {
            return 0;
        }
        let ip = match leer_region(env, paquete, inicio, longitud) {
            Some(v) => v,
            None => return 0,
        };
        let rangos = bloquear(rangos());
        a_booleano(rangos.coincide(&ip, 0, ip.len()))
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheInicializar(
    env: JniEnv,
    _obj: JObject,
    ttl: JInt,
    max: JInt,
    hits: JLong,
    misses: JLong,
    datos: JByteArray,
) -> JBoolean {
    seguro(0, || {
        let datos = match leer_byte_array(env, datos) {
            Some(v) => v,
            None => return 0,
        };
        let mut cache = bloquear(cache());
        a_booleano(cache.inicializar(ttl, max, hits, misses, &datos).is_some())
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheObtener(
    env: JniEnv,
    _obj: JObject,
    clave: JString,
) -> JByteArray {
    seguro(ptr::null_mut(), || {
        let clave = match leer_string(env, clave) {
            Some(v) => v,
            None => return ptr::null_mut(),
        };
        let mut cache = bloquear(cache());
        byte_array_o_nulo(env, cache.obtener(&clave))
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheGuardar(
    env: JniEnv,
    _obj: JObject,
    clave: JString,
    respuesta: JByteArray,
    tipo: JInt,
    ttl: JInt,
) {
    seguro((), || {
        let clave = match leer_string(env, clave) {
            Some(v) => v,
            None => return,
        };
        let respuesta = match leer_byte_array(env, respuesta) {
            Some(v) => v,
            None => return,
        };
        let mut cache = bloquear(cache());
        cache.guardar(&clave, &respuesta, tipo, ttl);
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheConfigurar(
    env: JniEnv,
    _obj: JObject,
    ttl: JInt,
    max: JInt,
) {
    let _ = env;
    seguro((), || {
        let mut cache = bloquear(cache());
        cache.configurar(ttl, max);
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheExportar(
    env: JniEnv,
    _obj: JObject,
) -> JByteArray {
    seguro(ptr::null_mut(), || {
        let cache = bloquear(cache());
        let datos = cache.exportar();
        crear_byte_array(env, &datos)
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheHits(
    env: JniEnv,
    _obj: JObject,
) -> JLong {
    let _ = env;
    seguro(0, || {
        let cache = bloquear(cache());
        cache.hits()
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheMisses(
    env: JniEnv,
    _obj: JObject,
) -> JLong {
    let _ = env;
    seguro(0, || {
        let cache = bloquear(cache());
        cache.misses()
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheLimpiar(
    _env: JniEnv,
    _obj: JObject,
) {
    seguro((), || {
        let mut cache = bloquear(cache());
        cache.limpiar();
    })
}

#[no_mangle]
#[allow(non_snake_case)]
pub unsafe extern "system" fn Java_com_ejemplo_blorek_NucleoRust_nativaCacheTamano(
    _env: JniEnv,
    _obj: JObject,
) -> JInt {
    seguro(0, || {
        let cache = bloquear(cache());
        cache.tamano()
    })
}
