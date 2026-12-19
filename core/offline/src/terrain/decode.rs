use std::io::Cursor;

use image_webp::WebPDecoder;

use crate::error::{Error, Result};

pub const TILE_SIZE: usize = 256;

pub fn heights(webp: &[u8]) -> Result<Vec<f32>> {
    let unreadable = |error: image_webp::DecodingError| {
        Error::Format(format!("tassello del terreno illeggibile: {error}"))
    };
    let mut decoder = WebPDecoder::new(Cursor::new(webp)).map_err(unreadable)?;
    let side = TILE_SIZE as u32;
    if decoder.dimensions() != (side, side) {
        return Err(Error::Format(
            "tassello del terreno di dimensioni inattese".into(),
        ));
    }
    let channels = if decoder.has_alpha() { 4 } else { 3 };
    let mut pixels = vec![0; TILE_SIZE * TILE_SIZE * channels];
    decoder.read_image(&mut pixels).map_err(unreadable)?;
    Ok(pixels.chunks_exact(channels).map(height).collect())
}

fn height(pixel: &[u8]) -> f32 {
    let value = u32::from(pixel[0]) << 16 | u32::from(pixel[1]) << 8 | u32::from(pixel[2]);
    if value == 0 {
        f32::NAN
    } else {
        (-10000.0 + f64::from(value) * 0.1) as f32
    }
}
