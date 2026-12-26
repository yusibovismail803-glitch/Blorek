pub struct Cidr {
    pub red: Vec<u8>,
    pub prefijo: u8,
}

pub struct RangosIp {
    rangos: Vec<Cidr>,
}

impl RangosIp {
    pub fn nuevo() -> Self {
        Self { rangos: Vec::new() }
    }

    pub fn cargar_serializado(&mut self, datos: &[u8]) -> Option<()> {
        let mut lista = Vec::new();
        let mut i = 0usize;
        while i < datos.len() {
            let longitud = datos[i] as usize;
            if longitud != 4 && longitud != 16 {
                return None;
            }
            i += 1;
            if i + longitud + 1 > datos.len() {
                return None;
            }
            let red = datos[i..i + longitud].to_vec();
            i += longitud;
            let prefijo = datos[i];
            i += 1;
            if prefijo as usize > longitud * 8 {
                return None;
            }
            lista.push(Cidr { red, prefijo });
        }
        self.rangos = lista;
        Some(())
    }

    pub fn coincide(&self, paquete: &[u8], inicio: usize, longitud: usize) -> bool {
        if longitud == 0 || inicio.checked_add(longitud).map_or(true, |fin| fin > paquete.len()) {
            return false;
        }
        let ip = &paquete[inicio..inicio + longitud];
        for rango in &self.rangos {
            if rango.red.len() != longitud {
                continue;
            }
            if coincide_prefijo(ip, &rango.red, rango.prefijo as usize) {
                return true;
            }
        }
        false
    }
}

fn coincide_prefijo(ip: &[u8], red: &[u8], prefijo: usize) -> bool {
    let bytes_completos = prefijo / 8;
    for i in 0..bytes_completos {
        if ip[i] != red[i] {
            return false;
        }
    }
    let bits_restantes = prefijo % 8;
    if bits_restantes == 0 {
        return true;
    }
    if bytes_completos >= red.len() {
        return true;
    }
    let mascara = ((0xFFu16 << (8 - bits_restantes)) & 0xFF) as u8;
    (ip[bytes_completos] & mascara) == (red[bytes_completos] & mascara)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn serializar(rangos: &[(Vec<u8>, u8)]) -> Vec<u8> {
        let mut salida = Vec::new();
        for (red, prefijo) in rangos {
            salida.push(red.len() as u8);
            salida.extend_from_slice(red);
            salida.push(*prefijo);
        }
        salida
    }

    #[test]
    fn coincide_ipv4_e_ipv6() {
        let mut r = RangosIp::nuevo();
        let datos = serializar(&[
            (vec![62, 0, 96, 176], 32),
            (vec![10, 0, 0, 0], 8),
            (vec![0x20, 0x01, 0x0d, 0xb8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0], 128),
        ]);
        assert!(r.cargar_serializado(&datos).is_some());
        let paquete = [0u8, 0, 0, 0, 62, 0, 96, 176, 1, 2];
        assert!(r.coincide(&paquete, 4, 4));
        assert!(!r.coincide(&paquete, 4, 3));
        assert!(r.coincide(&[10, 1, 2, 3], 0, 4));
        assert!(!r.coincide(&[11, 1, 2, 3], 0, 4));
        let v6 = [0x20, 0x01, 0x0d, 0xb8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5];
        assert!(!r.coincide(&v6, 0, 16));
        let v6_red = [0x20, 0x01, 0x0d, 0xb8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0];
        assert!(r.coincide(&v6_red, 0, 16));
        assert!(!r.coincide(&v6, 10, 16));
    }

    #[test]
    fn mascara_parcial() {
        let mut r = RangosIp::nuevo();
        assert!(r.cargar_serializado(&serializar(&[(vec![192, 168, 0, 0], 20)])).is_some());
        assert!(r.coincide(&[192, 168, 15, 255], 0, 4));
        assert!(!r.coincide(&[192, 168, 16, 0], 0, 4));
        assert!(r.cargar_serializado(&[5, 1, 2, 3, 4, 8]).is_none());
        assert!(r.cargar_serializado(&[4, 1, 2]).is_none());
    }
}
