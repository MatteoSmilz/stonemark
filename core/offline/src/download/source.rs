use std::time::Duration;

use ureq::{Agent, Body, http::Response};

use crate::error::{Error, Result};
use crate::ranges::ByteRange;

pub trait RangeSource {
    fn read(&self, range: ByteRange) -> Result<Vec<u8>>;
}

pub struct HttpSource {
    url: String,
    agent: Agent,
}

const MAX_BODY: u64 = 256 * 1024 * 1024;
const TIMEOUT: Duration = Duration::from_secs(60);

impl HttpSource {
    pub fn new(url: &str) -> Self {
        let config = Agent::config_builder()
            .timeout_global(Some(TIMEOUT))
            .build();
        Self {
            url: url.to_owned(),
            agent: config.into(),
        }
    }

    /// Un file intero, per esempio il catalogo.
    pub fn get(url: &str) -> Result<Vec<u8>> {
        body(ureq::get(url).call().map_err(network)?)
    }
}

impl RangeSource for HttpSource {
    fn read(&self, range: ByteRange) -> Result<Vec<u8>> {
        let response = self
            .agent
            .get(&self.url)
            .header("Range", format!("bytes={}-{}", range.start, range.end - 1))
            .call()
            .map_err(network)?;
        if response.status().as_u16() != 206 {
            return Err(Error::Network(format!(
                "risposta {} invece di 206: il server non risponde alle richieste a pezzi",
                response.status()
            )));
        }
        let bytes = body(response)?;
        if bytes.len() as u64 != range.len() {
            return Err(Error::Network(format!(
                "ricevuti {} byte invece di {}",
                bytes.len(),
                range.len()
            )));
        }
        Ok(bytes)
    }
}

fn body(mut response: Response<Body>) -> Result<Vec<u8>> {
    response
        .body_mut()
        .with_config()
        .limit(MAX_BODY)
        .read_to_vec()
        .map_err(network)
}

fn network(error: ureq::Error) -> Error {
    Error::Network(error.to_string())
}
