use crate::error::{Error, Result};
use crate::ranges::ByteRange;

pub const HEADER_LENGTH: u64 = 127;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Compression {
    None,
    Gzip,
}

#[derive(Clone, Debug)]
pub struct Header {
    pub root_directory: ByteRange,
    pub metadata: ByteRange,
    pub leaf_directories_offset: u64,
    pub tile_data_offset: u64,
    pub internal_compression: Compression,
    pub min_zoom: u8,
    pub max_zoom: u8,
}

impl Header {
    pub fn parse(bytes: &[u8]) -> Result<Header> {
        if bytes.len() < HEADER_LENGTH as usize || &bytes[0..7] != b"PMTiles" {
            return Err(Error::Format("intestazione mancante".into()));
        }
        if bytes[7] != 3 {
            return Err(Error::Format(format!(
                "versione {} non supportata",
                bytes[7]
            )));
        }
        let internal_compression = match bytes[97] {
            1 => Compression::None,
            2 => Compression::Gzip,
            other => {
                return Err(Error::Format(format!(
                    "compressione degli indici {other} non supportata"
                )));
            }
        };
        Ok(Header {
            root_directory: ByteRange::new(u64_at(bytes, 8), u64_at(bytes, 16)),
            metadata: ByteRange::new(u64_at(bytes, 24), u64_at(bytes, 32)),
            leaf_directories_offset: u64_at(bytes, 40),
            tile_data_offset: u64_at(bytes, 56),
            internal_compression,
            min_zoom: bytes[100],
            max_zoom: bytes[101],
        })
    }
}

fn u64_at(bytes: &[u8], at: usize) -> u64 {
    u64::from_le_bytes(bytes[at..at + 8].try_into().expect("8 byte"))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_header_is_read_from_its_fixed_positions() {
        let mut bytes = vec![0u8; HEADER_LENGTH as usize];
        bytes[0..7].copy_from_slice(b"PMTiles");
        bytes[7] = 3;
        bytes[8..16].copy_from_slice(&127u64.to_le_bytes());
        bytes[16..24].copy_from_slice(&500u64.to_le_bytes());
        bytes[56..64].copy_from_slice(&4096u64.to_le_bytes());
        bytes[97] = 2;
        bytes[100] = 8;
        bytes[101] = 14;

        let header = Header::parse(&bytes).unwrap();
        assert_eq!(header.root_directory, ByteRange::new(127, 500));
        assert_eq!(header.tile_data_offset, 4096);
        assert_eq!(header.internal_compression, Compression::Gzip);
        assert_eq!((header.min_zoom, header.max_zoom), (8, 14));
    }

    #[test]
    fn other_files_are_rejected() {
        assert!(Header::parse(&[0u8; 127]).is_err());
    }
}
