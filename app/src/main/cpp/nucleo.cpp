#include "nucleo.h"

#include <stdint.h>
#include <stdlib.h>
#include <string.h>

namespace blorek {

namespace {

const size_t LARGO_MAXIMO_SIZE_T = static_cast<size_t>(-1);
const int32_t TTL_MAXIMO = 2147483647;

uint16_t leerU16(const uint8_t* datos, size_t pos) {
    return static_cast<uint16_t>((static_cast<uint16_t>(datos[pos]) << 8) | datos[pos + 1]);
}

void escribirU16(uint8_t* datos, size_t pos, uint16_t valor) {
    datos[pos] = static_cast<uint8_t>(valor >> 8);
    datos[pos + 1] = static_cast<uint8_t>(valor & 0xFF);
}

bool saltarNombre(const uint8_t* datos, size_t longitud, size_t inicio, size_t& fin) {
    size_t pos = inicio;
    size_t saltos = 0;
    while (pos < longitud && saltos < 128) {
        const size_t largo = datos[pos];
        if (largo == 0) {
            fin = pos + 1;
            return true;
        }
        if ((largo & 0xC0) == 0xC0) {
            if (pos + 2 <= longitud) {
                fin = pos + 2;
                return true;
            }
            return false;
        }
        if (largo > 63 || pos + 1 + largo > longitud) {
            return false;
        }
        pos += 1 + largo;
        saltos++;
    }
    return false;
}

int32_t leerU32ComoI32(const uint8_t* datos, size_t pos, size_t longitud) {
    if (pos + 4 > longitud) {
        return 0;
    }
    const uint32_t valor =
        (static_cast<uint32_t>(datos[pos]) << 24) |
        (static_cast<uint32_t>(datos[pos + 1]) << 16) |
        (static_cast<uint32_t>(datos[pos + 2]) << 8) |
        static_cast<uint32_t>(datos[pos + 3]);
    return static_cast<int32_t>(valor);
}

bool coincidePrefijo(const uint8_t* ip, const uint8_t* red, size_t largoRed, size_t prefijo) {
    const size_t bytesCompletos = prefijo / 8;
    for (size_t i = 0; i < bytesCompletos; i++) {
        if (ip[i] != red[i]) {
            return false;
        }
    }
    const size_t bitsRestantes = prefijo % 8;
    if (bitsRestantes == 0) {
        return true;
    }
    if (bytesCompletos >= largoRed) {
        return true;
    }
    const uint8_t mascara = static_cast<uint8_t>((0xFFu << (8 - bitsRestantes)) & 0xFFu);
    return (ip[bytesCompletos] & mascara) == (red[bytesCompletos] & mascara);
}

}

Buffer::Buffer() : datos_(nullptr), largo_(0), capacidad_(0) {
}

Buffer::~Buffer() {
    free(datos_);
}

bool Buffer::asegurar(size_t requerido) {
    if (requerido <= capacidad_) {
        return true;
    }
    size_t nuevaCapacidad = capacidad_ == 0 ? 64 : capacidad_;
    while (nuevaCapacidad < requerido) {
        if (nuevaCapacidad > LARGO_MAXIMO_SIZE_T / 2) {
            nuevaCapacidad = requerido;
            break;
        }
        nuevaCapacidad *= 2;
    }
    uint8_t* nuevosDatos = static_cast<uint8_t*>(realloc(datos_, nuevaCapacidad));
    if (nuevosDatos == nullptr) {
        return false;
    }
    datos_ = nuevosDatos;
    capacidad_ = nuevaCapacidad;
    return true;
}

bool Buffer::redimensionar(size_t nuevoLargo, uint8_t valor) {
    if (!asegurar(nuevoLargo)) {
        return false;
    }
    if (nuevoLargo > largo_) {
        memset(datos_ + largo_, valor, nuevoLargo - largo_);
    }
    largo_ = nuevoLargo;
    return true;
}

bool Buffer::asignar(const uint8_t* datos, size_t largo) {
    if (largo > 0 && datos == nullptr) {
        return false;
    }
    if (!redimensionar(largo)) {
        return false;
    }
    if (largo > 0) {
        memcpy(datos_, datos, largo);
    }
    return true;
}

bool Buffer::agregar(const uint8_t* datos, size_t largo) {
    if (largo == 0) {
        return true;
    }
    if (datos == nullptr) {
        return false;
    }
    if (largo > LARGO_MAXIMO_SIZE_T - largo_) {
        return false;
    }
    const size_t nuevoLargo = largo_ + largo;
    if (!asegurar(nuevoLargo)) {
        return false;
    }
    memcpy(datos_ + largo_, datos, largo);
    largo_ = nuevoLargo;
    return true;
}

bool Buffer::agregarU16(uint16_t valor) {
    uint8_t bytes[2] = {
        static_cast<uint8_t>(valor >> 8),
        static_cast<uint8_t>(valor & 0xFF)
    };
    return agregar(bytes, sizeof(bytes));
}

bool Buffer::agregarU32(uint32_t valor) {
    uint8_t bytes[4] = {
        static_cast<uint8_t>((valor >> 24) & 0xFF),
        static_cast<uint8_t>((valor >> 16) & 0xFF),
        static_cast<uint8_t>((valor >> 8) & 0xFF),
        static_cast<uint8_t>(valor & 0xFF)
    };
    return agregar(bytes, sizeof(bytes));
}

void Buffer::limpiar() {
    largo_ = 0;
}

bool leerConsulta(const uint8_t* datos, size_t longitud, ConsultaDns& consulta) {
    if (datos == nullptr || longitud < 12) {
        return false;
    }
    const uint16_t id = leerU16(datos, 0);
    const uint16_t flags = leerU16(datos, 2);
    if ((flags & 0x8000) != 0) {
        return false;
    }
    const uint16_t preguntas = leerU16(datos, 4);
    if (preguntas < 1) {
        return false;
    }

    consulta.dominio.limpiar();
    size_t pos = 12;
    size_t partes = 0;
    while (pos < longitud && partes < 128) {
        const size_t largo = datos[pos];
        if (largo == 0) {
            pos += 1;
            break;
        }
        if ((largo & 0xC0) == 0xC0) {
            if (pos + 1 >= longitud) {
                return false;
            }
            pos += 2;
            break;
        }
        if (largo > 63 || pos + 1 + largo > longitud) {
            return false;
        }
        if (!consulta.dominio.vacio()) {
            const uint8_t punto = '.';
            if (!consulta.dominio.agregar(&punto, 1)) {
                return false;
            }
        }
        if (!consulta.dominio.agregar(datos + pos + 1, largo)) {
            return false;
        }
        pos += 1 + largo;
        partes++;
    }

    if (pos + 4 > longitud) {
        return false;
    }
    const uint16_t tipo = leerU16(datos, pos);
    const uint16_t clase = leerU16(datos, pos + 2);
    pos += 4;
    if (consulta.dominio.vacio()) {
        return false;
    }
    if (!consulta.pregunta.asignar(datos + 12, pos - 12)) {
        return false;
    }
    consulta.id = id;
    consulta.flags = flags;
    consulta.tipo = tipo;
    consulta.clase = clase;
    return true;
}

bool descriptorConsulta(const ConsultaDns& consulta, Buffer& salida) {
    salida.limpiar();
    return salida.agregarU16(consulta.id) &&
        salida.agregarU16(consulta.flags) &&
        salida.agregarU16(consulta.tipo) &&
        salida.agregarU16(consulta.clase) &&
        salida.agregarU32(static_cast<uint32_t>(consulta.pregunta.largo())) &&
        salida.agregarU32(static_cast<uint32_t>(consulta.dominio.largo())) &&
        salida.agregar(consulta.dominio.datos(), consulta.dominio.largo());
}

bool respuestaBloqueada(
    uint16_t id,
    uint16_t flags,
    uint16_t tipo,
    uint16_t clase,
    const uint8_t* pregunta,
    size_t longitudPregunta,
    Buffer& salida
) {
    if (pregunta == nullptr && longitudPregunta > 0) {
        return false;
    }
    const bool conIp = tipo == 1 || tipo == 28;
    const size_t longitudIp = tipo == 1 ? 4 : (tipo == 28 ? 16 : 0);
    if (longitudPregunta > LARGO_MAXIMO_SIZE_T - 12) {
        return false;
    }
    size_t tamano = 12 + longitudPregunta;
    if (conIp) {
        if (tamano > LARGO_MAXIMO_SIZE_T - 12 - longitudIp) {
            return false;
        }
        tamano += 12 + longitudIp;
    }
    if (!salida.redimensionar(tamano, 0)) {
        return false;
    }
    uint8_t* datos = salida.datos();

    escribirU16(datos, 0, id);
    const uint16_t rcode = conIp ? 0 : 3;
    const uint16_t flagsSalida = static_cast<uint16_t>(0x8000 | (flags & 0x0100) | 0x0080 | rcode);
    escribirU16(datos, 2, flagsSalida);
    escribirU16(datos, 4, 1);
    escribirU16(datos, 6, conIp ? 1 : 0);
    escribirU16(datos, 8, 0);
    escribirU16(datos, 10, 0);
    if (longitudPregunta > 0) {
        memcpy(datos + 12, pregunta, longitudPregunta);
    }

    if (conIp) {
        size_t p = 12 + longitudPregunta;
        datos[p] = 0xC0;
        datos[p + 1] = 0x0C;
        p += 2;
        escribirU16(datos, p, tipo);
        p += 2;
        escribirU16(datos, p, clase);
        p += 2;
        datos[p] = 0;
        datos[p + 1] = 0;
        datos[p + 2] = 0;
        datos[p + 3] = 30;
        p += 4;
        escribirU16(datos, p, static_cast<uint16_t>(longitudIp));
    }
    return true;
}

bool respuestaError(
    uint16_t id,
    uint16_t flags,
    const uint8_t* pregunta,
    size_t longitudPregunta,
    Buffer& salida
) {
    if (pregunta == nullptr && longitudPregunta > 0) {
        return false;
    }
    if (longitudPregunta > LARGO_MAXIMO_SIZE_T - 12) {
        return false;
    }
    if (!salida.redimensionar(12 + longitudPregunta, 0)) {
        return false;
    }
    uint8_t* datos = salida.datos();
    escribirU16(datos, 0, id);
    const uint16_t flagsSalida = static_cast<uint16_t>(0x8000 | (flags & 0x0100) | 0x0080 | 2);
    escribirU16(datos, 2, flagsSalida);
    escribirU16(datos, 4, 1);
    escribirU16(datos, 6, 0);
    escribirU16(datos, 8, 0);
    escribirU16(datos, 10, 0);
    if (longitudPregunta > 0) {
        memcpy(datos + 12, pregunta, longitudPregunta);
    }
    return true;
}

bool respuestaTruncada(const uint8_t* respuesta, size_t longitud) {
    return respuesta != nullptr && longitud >= 4 && (leerU16(respuesta, 2) & 0x0200) != 0;
}

int32_t ttlMinimo(const uint8_t* respuesta, size_t longitud) {
    if (respuesta == nullptr || longitud < 12) {
        return 0;
    }
    const size_t respuestas = leerU16(respuesta, 6);
    if (respuestas < 1) {
        return 0;
    }
    const size_t preguntas = leerU16(respuesta, 4);
    size_t pos = 12;
    for (size_t i = 0; i < preguntas; i++) {
        size_t fin = 0;
        if (!saltarNombre(respuesta, longitud, pos, fin)) {
            return 0;
        }
        pos = fin;
        if (pos + 4 > longitud) {
            return 0;
        }
        pos += 4;
    }
    int32_t minimo = TTL_MAXIMO;
    bool encontrado = false;
    for (size_t i = 0; i < respuestas; i++) {
        size_t fin = 0;
        if (!saltarNombre(respuesta, longitud, pos, fin)) {
            return 0;
        }
        pos = fin;
        if (pos + 10 > longitud) {
            return 0;
        }
        const uint16_t tipo = leerU16(respuesta, pos);
        const int32_t ttl = leerU32ComoI32(respuesta, pos + 4, longitud);
        const size_t largo = leerU16(respuesta, pos + 8);
        if (largo > longitud - pos - 10) {
            return 0;
        }
        pos += 10 + largo;
        if (tipo == 1 || tipo == 5 || tipo == 28) {
            if (!encontrado || ttl < minimo) {
                minimo = ttl;
                encontrado = true;
            }
        }
    }
    if (!encontrado) {
        return 0;
    }
    if (minimo < 0) {
        return 0;
    }
    if (minimo > 86400) {
        return 86400;
    }
    return minimo;
}

bool conId(const uint8_t* respuesta, size_t longitud, uint16_t id, Buffer& salida) {
    if (respuesta == nullptr && longitud > 0) {
        return false;
    }
    if (!salida.asignar(respuesta, longitud)) {
        return false;
    }
    if (salida.largo() >= 2) {
        escribirU16(salida.datos(), 0, id);
    }
    return true;
}

RangosIp::RangosIp() : rangos_(nullptr), cantidad_(0), capacidad_(0) {
}

RangosIp::~RangosIp() {
    free(rangos_);
}

bool RangosIp::reservar(size_t requerido) {
    if (requerido <= capacidad_) {
        return true;
    }
    if (requerido > LARGO_MAXIMO_SIZE_T / sizeof(Cidr)) {
        return false;
    }
    size_t nuevaCapacidad = capacidad_ == 0 ? 16 : capacidad_;
    while (nuevaCapacidad < requerido) {
        if (nuevaCapacidad > LARGO_MAXIMO_SIZE_T / (2 * sizeof(Cidr))) {
            nuevaCapacidad = requerido;
            break;
        }
        nuevaCapacidad *= 2;
    }
    Cidr* nuevos = static_cast<Cidr*>(realloc(rangos_, nuevaCapacidad * sizeof(Cidr)));
    if (nuevos == nullptr) {
        return false;
    }
    rangos_ = nuevos;
    capacidad_ = nuevaCapacidad;
    return true;
}

bool RangosIp::cargar(const uint8_t* datos, size_t longitud) {
    if (datos == nullptr && longitud > 0) {
        return false;
    }
    RangosIp nuevo;
    size_t i = 0;
    while (i < longitud) {
        const size_t largo = datos[i];
        if (largo != 4 && largo != 16) {
            return false;
        }
        i += 1;
        if (i + largo + 1 > longitud) {
            return false;
        }
        const uint8_t prefijo = datos[i + largo];
        if (static_cast<size_t>(prefijo) > largo * 8) {
            return false;
        }
        if (!nuevo.reservar(nuevo.cantidad_ + 1)) {
            return false;
        }
        Cidr cidr{};
        memcpy(cidr.red, datos + i, largo);
        cidr.largo = static_cast<uint8_t>(largo);
        cidr.prefijo = prefijo;
        nuevo.rangos_[nuevo.cantidad_++] = cidr;
        i += largo + 1;
    }
    Cidr* rangosViejos = rangos_;
    const size_t cantidadVieja = cantidad_;
    const size_t capacidadVieja = capacidad_;
    rangos_ = nuevo.rangos_;
    cantidad_ = nuevo.cantidad_;
    capacidad_ = nuevo.capacidad_;
    nuevo.rangos_ = rangosViejos;
    nuevo.cantidad_ = cantidadVieja;
    nuevo.capacidad_ = capacidadVieja;
    return true;
}

bool RangosIp::coincide(const uint8_t* ip, size_t longitud) const {
    if (ip == nullptr || longitud == 0) {
        return false;
    }
    for (size_t i = 0; i < cantidad_; i++) {
        const Cidr& rango = rangos_[i];
        if (rango.largo != longitud) {
            continue;
        }
        if (coincidePrefijo(ip, rango.red, rango.largo, rango.prefijo)) {
            return true;
        }
    }
    return false;
}

bool RangosIp::coincidePreparado(
    const uint8_t* paquete,
    size_t longitudPaquete,
    size_t inicio,
    size_t longitud
) const {
    if (paquete == nullptr || longitud == 0 || inicio > longitudPaquete) {
        return false;
    }
    if (longitud > longitudPaquete - inicio) {
        return false;
    }
    return coincide(paquete + inicio, longitud);
}

}
