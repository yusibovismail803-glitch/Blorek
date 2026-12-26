use std::collections::HashMap;
use std::time::{SystemTime, UNIX_EPOCH};

const MAX_RESPUESTA: usize = 1_048_576;

pub struct Entrada {
    pub respuesta: Vec<u8>,
    pub expiracion: i64,
    pub tipo: i32,
}

pub struct CacheNativo {
    cache: HashMap<String, Entrada>,
    ttl: i32,
    max: i32,
    hits: i64,
    misses: i64,
}

fn ahora_ms() -> i64 {
    match SystemTime::now().duration_since(UNIX_EPOCH) {
        Ok(d) => d.as_millis() as i64,
        Err(_) => 0,
    }
}

fn leer_u32(datos: &[u8], pos: &mut usize) -> Option<u32> {
    if *pos + 4 > datos.len() {
        return None;
    }
    let valor = u32::from_be_bytes([
        datos[*pos],
        datos[*pos + 1],
        datos[*pos + 2],
        datos[*pos + 3],
    ]);
    *pos += 4;
    Some(valor)
}

fn leer_i64(datos: &[u8], pos: &mut usize) -> Option<i64> {
    if *pos + 8 > datos.len() {
        return None;
    }
    let mut b = [0u8; 8];
    b.copy_from_slice(&datos[*pos..*pos + 8]);
    *pos += 8;
    Some(i64::from_be_bytes(b))
}

fn escribir_u32(salida: &mut Vec<u8>, valor: u32) {
    salida.extend_from_slice(&valor.to_be_bytes());
}

fn escribir_i64(salida: &mut Vec<u8>, valor: i64) {
    salida.extend_from_slice(&valor.to_be_bytes());
}

impl CacheNativo {
    pub fn nuevo() -> Self {
        Self {
            cache: HashMap::new(),
            ttl: 300,
            max: 1000,
            hits: 0,
            misses: 0,
        }
    }

    pub fn inicializar(
        &mut self,
        ttl: i32,
        max: i32,
        hits: i64,
        misses: i64,
        datos: &[u8],
    ) -> Option<()> {
        let mut cache = HashMap::new();
        if !datos.is_empty() {
            let mut pos = 0usize;
            let cantidad = leer_u32(datos, &mut pos)? as usize;
            if cantidad > datos.len() / 18 + 1 {
                return None;
            }
            for _ in 0..cantidad {
                let largo_clave = leer_u32(datos, &mut pos)? as usize;
                if largo_clave > 1024 || pos + largo_clave > datos.len() {
                    return None;
                }
                let clave = String::from_utf8(datos[pos..pos + largo_clave].to_vec()).ok()?;
                pos += largo_clave;
                let tipo = leer_u32(datos, &mut pos)? as i32;
                let expiracion = leer_i64(datos, &mut pos)?;
                let largo_respuesta = leer_u32(datos, &mut pos)? as usize;
                if largo_respuesta > MAX_RESPUESTA || pos + largo_respuesta > datos.len() {
                    return None;
                }
                let respuesta = datos[pos..pos + largo_respuesta].to_vec();
                pos += largo_respuesta;
                cache.insert(
                    clave,
                    Entrada {
                        respuesta,
                        expiracion,
                        tipo,
                    },
                );
            }
            if pos != datos.len() {
                return None;
            }
        }
        let ahora = ahora_ms();
        cache.retain(|_, e| e.expiracion > ahora);
        self.cache = cache;
        self.ttl = ttl.clamp(30, 86400);
        self.max = max.clamp(100, 10000);
        self.hits = hits;
        self.misses = misses;
        Some(())
    }

    pub fn exportar(&self) -> Vec<u8> {
        let ahora = ahora_ms();
        let vigentes: Vec<(&String, &Entrada)> = self
            .cache
            .iter()
            .filter(|(_, e)| e.expiracion > ahora)
            .collect();
        let mut salida = Vec::new();
        escribir_u32(&mut salida, vigentes.len() as u32);
        for (clave, entrada) in vigentes {
            let clave_bytes = clave.as_bytes();
            escribir_u32(&mut salida, clave_bytes.len() as u32);
            salida.extend_from_slice(clave_bytes);
            escribir_u32(&mut salida, entrada.tipo as u32);
            escribir_i64(&mut salida, entrada.expiracion);
            escribir_u32(&mut salida, entrada.respuesta.len() as u32);
            salida.extend_from_slice(&entrada.respuesta);
        }
        salida
    }

    pub fn obtener(&mut self, clave: &str) -> Option<Vec<u8>> {
        let ahora = ahora_ms();
        let vencida = match self.cache.get(clave) {
            None => {
                self.misses += 1;
                return None;
            }
            Some(e) => e.expiracion <= ahora,
        };
        if vencida {
            self.cache.remove(clave);
            self.misses += 1;
            return None;
        }
        self.hits += 1;
        self.cache.get(clave).map(|e| e.respuesta.clone())
    }

    pub fn guardar(&mut self, clave: &str, respuesta: &[u8], tipo: i32, ttl: i32) {
        if respuesta.len() < 12 || ttl <= 0 {
            return;
        }
        let ahora = ahora_ms();
        if self.cache.len() >= self.max as usize {
            self.cache.retain(|_, e| e.expiracion > ahora);
            if self.cache.len() >= self.max as usize {
                if let Some(clave_min) = self
                    .cache
                    .iter()
                    .min_by_key(|(_, e)| e.expiracion)
                    .map(|(k, _)| k.clone())
                {
                    self.cache.remove(&clave_min);
                }
            }
        }
        let seguro = ttl.clamp(30, 86400);
        let expiracion = ahora + seguro as i64 * 1000;
        self.cache.insert(
            clave.to_string(),
            Entrada {
                respuesta: respuesta.to_vec(),
                expiracion,
                tipo,
            },
        );
    }

    pub fn configurar(&mut self, ttl: i32, max: i32) {
        self.ttl = ttl.clamp(30, 86400);
        self.max = max.clamp(100, 10000);
    }

    pub fn hits(&self) -> i64 {
        self.hits
    }

    pub fn misses(&self) -> i64 {
        self.misses
    }

    pub fn limpiar(&mut self) {
        self.cache.clear();
        self.hits = 0;
        self.misses = 0;
    }

    pub fn tamano(&self) -> i32 {
        self.cache.len() as i32
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn datos_cache(entradas: &[(&str, &[u8], i32, i64)]) -> Vec<u8> {
        let mut salida = Vec::new();
        escribir_u32(&mut salida, entradas.len() as u32);
        for (clave, respuesta, tipo, exp) in entradas {
            escribir_u32(&mut salida, clave.len() as u32);
            salida.extend_from_slice(clave.as_bytes());
            escribir_u32(&mut salida, *tipo as u32);
            escribir_i64(&mut salida, *exp);
            escribir_u32(&mut salida, respuesta.len() as u32);
            salida.extend_from_slice(respuesta);
        }
        salida
    }

    #[test]
    fn guardar_obtener_y_expirar() {
        let mut c = CacheNativo::nuevo();
        c.inicializar(300, 1000, 2, 3, &[]).unwrap();
        assert_eq!(c.hits(), 2);
        assert_eq!(c.misses(), 3);
        let r = vec![1u8; 12];
        c.guardar("example.com|1", &r, 1, 60);
        assert_eq!(c.tamano(), 1);
        assert_eq!(c.obtener("example.com|1").unwrap(), r);
        assert_eq!(c.hits(), 3);
        assert!(c.obtener("otro|1").is_none());
        assert_eq!(c.misses(), 4);

        let vencido = datos_cache(&[("a|1", &r, 1, 1)]);
        c.inicializar(300, 1000, 0, 0, &vencido).unwrap();
        assert_eq!(c.tamano(), 0);
    }

    #[test]
    fn exportar_e_importar_conserva() {
        let mut c = CacheNativo::nuevo();
        c.inicializar(300, 1000, 0, 0, &[]).unwrap();
        let r = vec![9u8; 20];
        c.guardar("clave|28", &r, 28, 120);
        let datos = c.exportar();
        let mut c2 = CacheNativo::nuevo();
        c2.inicializar(300, 1000, 5, 6, &datos).unwrap();
        assert_eq!(c2.tamano(), 1);
        assert_eq!(c2.obtener("clave|28").unwrap(), r);
        assert_eq!(c2.hits(), 6);
        assert_eq!(c2.misses(), 6);
    }

    #[test]
    fn descarta_entradas_invalidas_y_respeta_max() {
        let mut c = CacheNativo::nuevo();
        assert!(c.inicializar(300, 100, 0, 0, &[0, 0, 0, 1, 0, 0, 0, 99]).is_none());
        c.inicializar(300, 100, 0, 0, &[]).unwrap();
        let r = vec![7u8; 12];
        for i in 0..100 {
            c.guardar(&format!("k{i}|1"), &r, 1, 100);
        }
        assert_eq!(c.tamano(), 100);
        c.guardar("nueva|1", &r, 1, 100);
        assert_eq!(c.tamano(), 100);
        assert!(c.obtener("nueva|1").is_some());
        c.limpiar();
        assert_eq!(c.tamano(), 0);
        assert_eq!(c.hits(), 0);
        assert_eq!(c.misses(), 0);
    }
}
