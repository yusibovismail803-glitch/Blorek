#pragma once

#include <stddef.h>
#include <stdint.h>

namespace blorek {

class Buffer {
public:
    Buffer();
    ~Buffer();

    Buffer(const Buffer&) = delete;
    Buffer& operator=(const Buffer&) = delete;

    bool redimensionar(size_t nuevoLargo, uint8_t valor = 0);
    bool asignar(const uint8_t* datos, size_t largo);
    bool agregar(const uint8_t* datos, size_t largo);
    bool agregarU16(uint16_t valor);
    bool agregarU32(uint32_t valor);
    void limpiar();

    uint8_t* datos() { return datos_; }
    const uint8_t* datos() const { return datos_; }
    size_t largo() const { return largo_; }
    bool vacio() const { return largo_ == 0; }

private:
    bool asegurar(size_t requerido);

    uint8_t* datos_;
    size_t largo_;
    size_t capacidad_;
};

struct ConsultaDns {
    uint16_t id;
    uint16_t flags;
    uint16_t tipo;
    uint16_t clase;
    Buffer dominio;
    Buffer pregunta;
};

bool leerConsulta(const uint8_t* datos, size_t longitud, ConsultaDns& consulta);
bool descriptorConsulta(const ConsultaDns& consulta, Buffer& salida);
bool respuestaBloqueada(
    uint16_t id,
    uint16_t flags,
    uint16_t tipo,
    uint16_t clase,
    const uint8_t* pregunta,
    size_t longitudPregunta,
    Buffer& salida
);
bool respuestaError(
    uint16_t id,
    uint16_t flags,
    const uint8_t* pregunta,
    size_t longitudPregunta,
    Buffer& salida
);
bool respuestaTruncada(const uint8_t* respuesta, size_t longitud);
int32_t ttlMinimo(const uint8_t* respuesta, size_t longitud);
bool conId(const uint8_t* respuesta, size_t longitud, uint16_t id, Buffer& salida);

struct Cidr {
    uint8_t red[16];
    uint8_t largo;
    uint8_t prefijo;
};

class RangosIp {
public:
    RangosIp();
    ~RangosIp();

    RangosIp(const RangosIp&) = delete;
    RangosIp& operator=(const RangosIp&) = delete;

    bool cargar(const uint8_t* datos, size_t longitud);
    bool coincide(const uint8_t* ip, size_t longitud) const;
    bool coincidePreparado(
        const uint8_t* paquete,
        size_t longitudPaquete,
        size_t inicio,
        size_t longitud
    ) const;

private:
    bool reservar(size_t requerido);

    Cidr* rangos_;
    size_t cantidad_;
    size_t capacidad_;
};

}
