use std::collections::{HashMap, HashSet};

const MAX_CACHE_DECISIONES: usize = 2048;

const DOMINIOS_PROTEGIDOS: &[&str] = &[
    "google.com",
    "googleapis.com",
    "googleapis.cn",
    "gstatic.com",
    "googleusercontent.com",
    "googlevideo.com",
    "gvt1.com",
    "gvt2.com",
    "gvt3.com",
    "youtube.com",
    "youtube-nocookie.com",
    "youtu.be",
    "yt.be",
    "ytimg.com",
    "ggpht.com",
    "tiktok.com",
    "tiktokv.com",
    "tiktokcdn.com",
    "tiktokcdn-us.com",
    "tiktokv.us",
    "tiktokw.us",
    "tiktokce.com",
    "ttwstatic.com",
    "musical.ly",
    "muscdn.com",
    "byteoversea.com",
    "ibytedtos.com",
    "ibyteimg.com",
    "byteimg.com",
    "byteacctimg.com",
    "bytedance.com",
    "bytedance.net",
    "isnssdk.com",
    "snssdk.com",
    "pstatp.com",
    "bytecdn.com",
    "amemv.com",
];

pub struct MotorReglas {
    dominios: HashSet<String>,
    excepciones: HashSet<String>,
    blanca: HashSet<String>,
    negra: HashSet<String>,
    cache: HashMap<String, bool>,
}

impl MotorReglas {
    pub fn nuevo() -> Self {
        Self {
            dominios: HashSet::new(),
            excepciones: HashSet::new(),
            blanca: HashSet::new(),
            negra: HashSet::new(),
            cache: HashMap::new(),
        }
    }

    pub fn cargar_dominios(&mut self, dominios: &str, excepciones: &str) {
        self.dominios = normalizar_conjunto(dominios);
        self.excepciones = normalizar_conjunto(excepciones);
        self.cache.clear();
    }

    pub fn actualizar_usuario(&mut self, blanca: &str, negra: &str) {
        self.blanca = normalizar_conjunto(blanca);
        self.negra = normalizar_conjunto(negra);
        self.cache.clear();
    }

    pub fn esta_bloqueado(&mut self, host: &str) -> bool {
        let h = normalizar_host(host);
        if h.is_empty() {
            return false;
        }
        if let Some(resultado) = self.cache.get(&h) {
            return *resultado;
        }
        let resultado = self.decidir(&h);
        if self.cache.len() >= MAX_CACHE_DECISIONES {
            self.cache.clear();
        }
        self.cache.insert(h, resultado);
        resultado
    }

    fn decidir(&self, h: &str) -> bool {
        if es_protegido_normalizado(h) {
            return false;
        }
        if coincide(h, &self.blanca) {
            return false;
        }
        if coincide(h, &self.negra) {
            return true;
        }
        if coincide(h, &self.excepciones) {
            return false;
        }
        coincide(h, &self.dominios)
    }
}

pub fn normalizar_host(host: &str) -> String {
    host.trim().to_lowercase().trim_end_matches('.').to_string()
}

fn normalizar_conjunto(texto: &str) -> HashSet<String> {
    let mut salida = HashSet::new();
    for linea in texto.split('\n') {
        let limpio = normalizar_host(linea);
        if !limpio.is_empty() {
            salida.insert(limpio);
        }
    }
    salida
}

fn coincide(host: &str, conjunto: &HashSet<String>) -> bool {
    if conjunto.is_empty() {
        return false;
    }
    if conjunto.contains(host) {
        return true;
    }
    let bytes = host.as_bytes();
    for (i, b) in bytes.iter().enumerate() {
        if *b == b'.' && conjunto.contains(&host[i + 1..]) {
            return true;
        }
    }
    false
}

pub fn es_protegido(host: &str) -> bool {
    let h = normalizar_host(host);
    !h.is_empty() && es_protegido_normalizado(&h)
}

fn es_protegido_normalizado(h: &str) -> bool {
    if h == "google" || h.starts_with("google.") || h.contains(".google.") {
        return true;
    }
    if DOMINIOS_PROTEGIDOS.contains(&h) {
        return true;
    }
    let mut inicio = 0usize;
    while let Some(rel) = h[inicio..].find('.') {
        let punto = inicio + rel;
        if DOMINIOS_PROTEGIDOS.contains(&&h[punto + 1..]) {
            return true;
        }
        inicio = punto + 1;
    }
    false
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reglas_prioridad_y_sufijos() {
        let mut motor = MotorReglas::nuevo();
        motor.cargar_dominios("ads.example.com\ntracker.net", "tracker.net");
        motor.actualizar_usuario("ok.example.com", "malo.org");
        assert!(motor.esta_bloqueado("ads.example.com"));
        assert!(motor.esta_bloqueado("sub.ADS.EXAMPLE.COM."));
        assert!(!motor.esta_bloqueado("tracker.net"));
        assert!(motor.esta_bloqueado("malo.org"));
        assert!(motor.esta_bloqueado("x.malo.org"));
        assert!(!motor.esta_bloqueado("ok.example.com"));
        assert!(!motor.esta_bloqueado("google.com"));
        assert!(!motor.esta_bloqueado("www.youtube.com"));
        assert!(!motor.esta_bloqueado(""));
    }

    #[test]
    fn excepciones_ganan_a_dominios() {
        let mut motor = MotorReglas::nuevo();
        motor.cargar_dominios("ads.example.com", "ads.example.com");
        motor.actualizar_usuario("", "");
        assert!(!motor.esta_bloqueado("ads.example.com"));
    }

    #[test]
    fn proteccion_google_y_tiktok() {
        assert!(es_protegido("google.com"));
        assert!(es_protegido("google.ru"));
        assert!(es_protegido("mail.google.co.uk"));
        assert!(es_protegido("www.youtube.com"));
        assert!(es_protegido("api.tiktok.com"));
        assert!(!es_protegido("notgoogle.com"));
    }
}
