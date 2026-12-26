pub struct Consulta {
    pub id: u16,
    pub flags: u16,
    pub dominio: Vec<u8>,
    pub tipo: u16,
    pub clase: u16,
    pub pregunta: Vec<u8>,
}

fn u16_be(datos: &[u8], pos: usize) -> u16 {
    ((datos[pos] as u16) << 8) | (datos[pos + 1] as u16)
}

fn escribir_u16(datos: &mut [u8], pos: usize, valor: u16) {
    datos[pos] = (valor >> 8) as u8;
    datos[pos + 1] = (valor & 0xFF) as u8;
}

pub fn leer_consulta(datos: &[u8]) -> Option<Consulta> {
    if datos.len() < 12 {
        return None;
    }
    let id = u16_be(datos, 0);
    let flags = u16_be(datos, 2);
    if (flags & 0x8000) != 0 {
        return None;
    }
    let preguntas = u16_be(datos, 4);
    if preguntas < 1 {
        return None;
    }

    let mut pos = 12usize;
    let mut dominio: Vec<u8> = Vec::new();
    let mut partes = 0usize;
    while pos < datos.len() && partes < 128 {
        let largo = datos[pos] as usize;
        if largo == 0 {
            pos += 1;
            break;
        }
        if (largo & 0xC0) == 0xC0 {
            if pos + 1 >= datos.len() {
                return None;
            }
            pos += 2;
            break;
        }
        if largo > 63 || pos + 1 + largo > datos.len() {
            return None;
        }
        if !dominio.is_empty() {
            dominio.push(b'.');
        }
        dominio.extend_from_slice(&datos[pos + 1..pos + 1 + largo]);
        pos += 1 + largo;
        partes += 1;
    }

    if pos + 4 > datos.len() {
        return None;
    }
    let tipo = u16_be(datos, pos);
    let clase = u16_be(datos, pos + 2);
    pos += 4;
    if dominio.is_empty() {
        return None;
    }
    let pregunta = datos[12..pos].to_vec();
    Some(Consulta {
        id,
        flags,
        dominio,
        tipo,
        clase,
        pregunta,
    })
}

pub fn descriptor_consulta(c: &Consulta) -> Vec<u8> {
    let mut salida = Vec::with_capacity(16 + c.dominio.len());
    salida.extend_from_slice(&c.id.to_be_bytes());
    salida.extend_from_slice(&c.flags.to_be_bytes());
    salida.extend_from_slice(&c.tipo.to_be_bytes());
    salida.extend_from_slice(&c.clase.to_be_bytes());
    salida.extend_from_slice(&(c.pregunta.len() as u32).to_be_bytes());
    salida.extend_from_slice(&(c.dominio.len() as u32).to_be_bytes());
    salida.extend_from_slice(&c.dominio);
    salida
}

pub fn respuesta_bloqueada(
    id: u16,
    flags: u16,
    tipo: u16,
    clase: u16,
    pregunta: &[u8],
) -> Vec<u8> {
    let con_ip = tipo == 1 || tipo == 28;
    let longitud_ip = if tipo == 1 {
        4usize
    } else if tipo == 28 {
        16usize
    } else {
        0usize
    };
    let tamano = 12 + pregunta.len() + if con_ip { 12 + longitud_ip } else { 0 };
    let mut salida = vec![0u8; tamano];

    escribir_u16(&mut salida, 0, id);
    let rcode: u16 = if con_ip { 0 } else { 3 };
    let flags_salida = 0x8000 | (flags & 0x0100) | 0x0080 | rcode;
    escribir_u16(&mut salida, 2, flags_salida);
    escribir_u16(&mut salida, 4, 1);
    escribir_u16(&mut salida, 6, if con_ip { 1 } else { 0 });
    escribir_u16(&mut salida, 8, 0);
    escribir_u16(&mut salida, 10, 0);
    salida[12..12 + pregunta.len()].copy_from_slice(pregunta);

    if con_ip {
        let mut p = 12 + pregunta.len();
        salida[p] = 0xC0;
        salida[p + 1] = 0x0C;
        p += 2;
        escribir_u16(&mut salida, p, tipo);
        p += 2;
        escribir_u16(&mut salida, p, clase);
        p += 2;
        salida[p] = 0;
        salida[p + 1] = 0;
        salida[p + 2] = 0;
        salida[p + 3] = 30;
        p += 4;
        escribir_u16(&mut salida, p, longitud_ip as u16);
    }
    salida
}

pub fn respuesta_error(id: u16, flags: u16, pregunta: &[u8]) -> Vec<u8> {
    let mut salida = vec![0u8; 12 + pregunta.len()];
    escribir_u16(&mut salida, 0, id);
    let flags_salida = 0x8000 | (flags & 0x0100) | 0x0080 | 2;
    escribir_u16(&mut salida, 2, flags_salida);
    escribir_u16(&mut salida, 4, 1);
    escribir_u16(&mut salida, 6, 0);
    escribir_u16(&mut salida, 8, 0);
    escribir_u16(&mut salida, 10, 0);
    salida[12..12 + pregunta.len()].copy_from_slice(pregunta);
    salida
}

pub fn respuesta_truncada(respuesta: &[u8]) -> bool {
    respuesta.len() >= 4 && (u16_be(respuesta, 2) & 0x0200) != 0
}

fn saltar_nombre(datos: &[u8], inicio: usize) -> Option<usize> {
    let mut pos = inicio;
    let mut saltos = 0usize;
    while pos < datos.len() && saltos < 128 {
        let largo = datos[pos] as usize;
        if largo == 0 {
            return Some(pos + 1);
        }
        if (largo & 0xC0) == 0xC0 {
            return if pos + 2 <= datos.len() { Some(pos + 2) } else { None };
        }
        if largo > 63 || pos + 1 + largo > datos.len() {
            return None;
        }
        pos += 1 + largo;
        saltos += 1;
    }
    None
}

fn leer_u32_como_i32(datos: &[u8], pos: usize) -> i32 {
    if pos + 4 > datos.len() {
        return 0;
    }
    (((datos[pos] as u32) << 24)
        | ((datos[pos + 1] as u32) << 16)
        | ((datos[pos + 2] as u32) << 8)
        | (datos[pos + 3] as u32)) as i32
}

pub fn ttl_minimo(respuesta: &[u8]) -> i32 {
    if respuesta.len() < 12 {
        return 0;
    }
    let respuestas = u16_be(respuesta, 6) as usize;
    if respuestas < 1 {
        return 0;
    }
    let preguntas = u16_be(respuesta, 4) as usize;
    let mut pos = 12usize;
    for _ in 0..preguntas {
        pos = match saltar_nombre(respuesta, pos) {
            Some(p) => p,
            None => return 0,
        };
        if pos + 4 > respuesta.len() {
            return 0;
        }
        pos += 4;
    }
    let mut minimo: i32 = i32::MAX;
    for _ in 0..respuestas {
        pos = match saltar_nombre(respuesta, pos) {
            Some(p) => p,
            None => return 0,
        };
        if pos + 10 > respuesta.len() {
            return 0;
        }
        let tipo = u16_be(respuesta, pos);
        let ttl = leer_u32_como_i32(respuesta, pos + 4);
        let largo = u16_be(respuesta, pos + 8) as usize;
        pos += 10 + largo;
        if pos > respuesta.len() {
            return 0;
        }
        if tipo == 1 || tipo == 5 || tipo == 28 {
            if ttl < minimo {
                minimo = ttl;
            }
        }
    }
    if minimo == i32::MAX {
        return 0;
    }
    minimo.clamp(0, 86400)
}

pub fn con_id(respuesta: &[u8], id: u16) -> Vec<u8> {
    let mut salida = respuesta.to_vec();
    if salida.len() >= 2 {
        escribir_u16(&mut salida, 0, id);
    }
    salida
}

#[cfg(test)]
mod tests {
    use super::*;

    fn consulta(dominio: &str, tipo: u16) -> Vec<u8> {
        let mut salida = vec![
            0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        ];
        for parte in dominio.split('.') {
            salida.push(parte.len() as u8);
            salida.extend_from_slice(parte.as_bytes());
        }
        salida.push(0);
        salida.extend_from_slice(&tipo.to_be_bytes());
        salida.extend_from_slice(&1u16.to_be_bytes());
        salida
    }

    #[test]
    fn leer_consulta_valida_e_invalida() {
        let datos = consulta("ads.example.com", 1);
        let c = leer_consulta(&datos).unwrap();
        assert_eq!(c.id, 0x1234);
        assert_eq!(c.flags, 0x0100);
        assert_eq!(c.dominio, b"ads.example.com");
        assert_eq!(c.tipo, 1);
        assert_eq!(c.clase, 1);
        assert_eq!(c.pregunta, datos[12..].to_vec());
        assert!(leer_consulta(&datos[..11]).is_none());
        let mut respuesta = datos.clone();
        respuesta[2] |= 0x80;
        assert!(leer_consulta(&respuesta).is_none());
    }

    #[test]
    fn descriptor_conserva_campos() {
        let datos = consulta("www.example.org", 28);
        let c = leer_consulta(&datos).unwrap();
        let d = descriptor_consulta(&c);
        assert_eq!(u16_be(&d, 0), 0x1234);
        assert_eq!(u16_be(&d, 2), 0x0100);
        assert_eq!(u16_be(&d, 4), 28);
        assert_eq!(u16_be(&d, 6), 1);
        assert_eq!(u32_be(&d, 8) as usize, c.pregunta.len());
        assert_eq!(u32_be(&d, 12) as usize, c.dominio.len());
        assert_eq!(&d[16..], b"www.example.org");
    }

    fn u32_be(d: &[u8], p: usize) -> u32 {
        u32::from_be_bytes([d[p], d[p + 1], d[p + 2], d[p + 3]])
    }

    #[test]
    fn respuesta_bloqueada_ipv4_e_ipv6() {
        let datos = consulta("ads.example.com", 1);
        let c = leer_consulta(&datos).unwrap();
        let r = respuesta_bloqueada(c.id, c.flags, c.tipo, c.clase, &c.pregunta);
        assert_eq!(r.len(), 12 + c.pregunta.len() + 16);
        assert_eq!(u16_be(&r, 0), 0x1234);
        assert_eq!(u16_be(&r, 2), 0x8180);
        assert_eq!(u16_be(&r, 6), 1);
        assert_eq!(&r[12..12 + c.pregunta.len()], c.pregunta.as_slice());
        let p = 12 + c.pregunta.len();
        assert_eq!(&r[p..p + 2], &[0xC0, 0x0C]);
        assert_eq!(u16_be(&r, p + 2), 1);
        assert_eq!(u16_be(&r, p + 4), 1);
        assert_eq!(&r[p + 6..p + 10], &[0, 0, 0, 30]);
        assert_eq!(u16_be(&r, p + 10), 4);
        assert_eq!(r.len(), p + 12 + 4);

        let c6 = leer_consulta(&consulta("ads.example.com", 28)).unwrap();
        let r6 = respuesta_bloqueada(c6.id, c6.flags, c6.tipo, c6.clase, &c6.pregunta);
        assert_eq!(u16_be(&r6, p + 10), 16);
        assert_eq!(r6.len(), p + 12 + 16);
    }

    #[test]
    fn respuesta_nxdomain_y_error() {
        let datos = consulta("ads.example.com", 16);
        let c = leer_consulta(&datos).unwrap();
        let r = respuesta_bloqueada(c.id, c.flags, c.tipo, c.clase, &c.pregunta);
        assert_eq!(r.len(), 12 + c.pregunta.len());
        assert_eq!(u16_be(&r, 2), 0x8183);
        assert_eq!(u16_be(&r, 6), 0);
        let e = respuesta_error(c.id, c.flags, &c.pregunta);
        assert_eq!(u16_be(&e, 2), 0x8182);
        assert_eq!(e.len(), 12 + c.pregunta.len());
    }

    #[test]
    fn ttl_y_truncada() {
        let c = leer_consulta(&consulta("a.example.com", 1)).unwrap();
        let mut r = respuesta_bloqueada(c.id, c.flags, c.tipo, c.clase, &c.pregunta);
        assert_eq!(ttl_minimo(&r), 30);
        assert!(!respuesta_truncada(&r));
        r[2] |= 0x02;
        assert!(respuesta_truncada(&r));
        assert_eq!(ttl_minimo(&vec![0u8; 5]), 0);
    }

    #[test]
    fn con_id_cambia_solo_id() {
        let r = vec![0x12, 0x34, 1, 2, 3];
        let c = con_id(&r, 0xABCD);
        assert_eq!(c, vec![0xAB, 0xCD, 1, 2, 3]);
        assert_eq!(r[0], 0x12);
        assert_eq!(con_id(&[7], 9), vec![7]);
    }
}
