#include <jni.h>
#include <pthread.h>

#include "nucleo.h"

namespace {

pthread_mutex_t g_mutex = PTHREAD_MUTEX_INITIALIZER;
blorek::RangosIp g_rangos;

class Bloqueo {
public:
    Bloqueo() {
        pthread_mutex_lock(&g_mutex);
    }

    ~Bloqueo() {
        pthread_mutex_unlock(&g_mutex);
    }

    Bloqueo(const Bloqueo&) = delete;
    Bloqueo& operator=(const Bloqueo&) = delete;
};

const size_t JSIZE_MAXIMO = 2147483647u;

uint16_t aU16(jint valor) {
    return static_cast<uint16_t>(static_cast<uint32_t>(valor) & 0xFFFFu);
}

bool leerBytes(JNIEnv* env, jbyteArray arreglo, blorek::Buffer& salida) {
    if (arreglo == nullptr) {
        return false;
    }
    const jsize longitud = env->GetArrayLength(arreglo);
    if (longitud < 0) {
        return false;
    }
    if (!salida.redimensionar(static_cast<size_t>(longitud))) {
        return false;
    }
    if (longitud > 0) {
        env->GetByteArrayRegion(
            arreglo,
            0,
            longitud,
            reinterpret_cast<jbyte*>(salida.datos())
        );
        if (env->ExceptionCheck()) {
            return false;
        }
    }
    return true;
}

jbyteArray crearBytes(JNIEnv* env, const blorek::Buffer& datos) {
    if (datos.largo() > JSIZE_MAXIMO) {
        return nullptr;
    }
    jbyteArray arreglo = env->NewByteArray(static_cast<jsize>(datos.largo()));
    if (arreglo == nullptr) {
        return nullptr;
    }
    if (datos.largo() > 0) {
        env->SetByteArrayRegion(
            arreglo,
            0,
            static_cast<jsize>(datos.largo()),
            reinterpret_cast<const jbyte*>(datos.datos())
        );
        if (env->ExceptionCheck()) {
            return nullptr;
        }
    }
    return arreglo;
}

}

extern "C" {

JNIEXPORT jbyteArray JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaLeerConsulta(
    JNIEnv* env,
    jobject,
    jbyteArray datosJava
) {
    blorek::Buffer datos;
    if (!leerBytes(env, datosJava, datos)) {
        return nullptr;
    }
    blorek::ConsultaDns consulta;
    if (!blorek::leerConsulta(datos.datos(), datos.largo(), consulta)) {
        return nullptr;
    }
    blorek::Buffer descriptor;
    if (!blorek::descriptorConsulta(consulta, descriptor)) {
        return nullptr;
    }
    return crearBytes(env, descriptor);
}

JNIEXPORT jbyteArray JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaRespuestaBloqueada(
    JNIEnv* env,
    jobject,
    jint id,
    jint flags,
    jint tipo,
    jint clase,
    jbyteArray preguntaJava
) {
    blorek::Buffer pregunta;
    if (!leerBytes(env, preguntaJava, pregunta)) {
        return nullptr;
    }
    blorek::Buffer respuesta;
    if (!blorek::respuestaBloqueada(
            aU16(id),
            aU16(flags),
            aU16(tipo),
            aU16(clase),
            pregunta.datos(),
            pregunta.largo(),
            respuesta
        )) {
        return nullptr;
    }
    return crearBytes(env, respuesta);
}

JNIEXPORT jbyteArray JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaRespuestaError(
    JNIEnv* env,
    jobject,
    jint id,
    jint flags,
    jbyteArray preguntaJava
) {
    blorek::Buffer pregunta;
    if (!leerBytes(env, preguntaJava, pregunta)) {
        return nullptr;
    }
    blorek::Buffer respuesta;
    if (!blorek::respuestaError(
            aU16(id),
            aU16(flags),
            pregunta.datos(),
            pregunta.largo(),
            respuesta
        )) {
        return nullptr;
    }
    return crearBytes(env, respuesta);
}

JNIEXPORT jboolean JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaRespuestaTruncada(
    JNIEnv* env,
    jobject,
    jbyteArray respuestaJava
) {
    blorek::Buffer respuesta;
    if (!leerBytes(env, respuestaJava, respuesta)) {
        return 0;
    }
    return blorek::respuestaTruncada(respuesta.datos(), respuesta.largo()) ? 1 : 0;
}

JNIEXPORT jint JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaTtlMinimo(
    JNIEnv* env,
    jobject,
    jbyteArray respuestaJava
) {
    blorek::Buffer respuesta;
    if (!leerBytes(env, respuestaJava, respuesta)) {
        return 0;
    }
    return static_cast<jint>(blorek::ttlMinimo(respuesta.datos(), respuesta.largo()));
}

JNIEXPORT jbyteArray JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaConId(
    JNIEnv* env,
    jobject,
    jbyteArray respuestaJava,
    jint id
) {
    blorek::Buffer respuesta;
    if (!leerBytes(env, respuestaJava, respuesta)) {
        return nullptr;
    }
    blorek::Buffer salida;
    if (!blorek::conId(respuesta.datos(), respuesta.largo(), aU16(id), salida)) {
        return nullptr;
    }
    return crearBytes(env, salida);
}

JNIEXPORT jboolean JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaCargarRangosIp(
    JNIEnv* env,
    jobject,
    jbyteArray datosJava
) {
    blorek::Buffer datos;
    if (!leerBytes(env, datosJava, datos)) {
        return 0;
    }
    Bloqueo bloqueo;
    return g_rangos.cargar(datos.datos(), datos.largo()) ? 1 : 0;
}

JNIEXPORT jboolean JNICALL Java_com_ejemplo_blorek_NucleoCpp_nativaCoincidirIp(
    JNIEnv* env,
    jobject,
    jbyteArray paqueteJava,
    jint inicio,
    jint longitud
) {
    if (inicio < 0 || longitud <= 0 || longitud > 16) {
        return 0;
    }
    blorek::Buffer paquete;
    if (!leerBytes(env, paqueteJava, paquete)) {
        return 0;
    }
    const size_t inicioSeguro = static_cast<size_t>(inicio);
    const size_t longitudSegura = static_cast<size_t>(longitud);
    if (inicioSeguro > paquete.largo() || longitudSegura > paquete.largo() - inicioSeguro) {
        return 0;
    }
    Bloqueo bloqueo;
    return g_rangos.coincidePreparado(
        paquete.datos(),
        paquete.largo(),
        inicioSeguro,
        longitudSegura
    ) ? 1 : 0;
}

}
