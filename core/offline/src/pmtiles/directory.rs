use std::io::Read;

use flate2::read::GzDecoder;

use crate::error::{Error, Result};
use crate::pmtiles::header::Compression;
use crate::ranges::ByteRange;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Entry {
    pub tile_id: u64,
    pub offset: u64,
    pub length: u64,
    pub run_length: u32,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Lookup {
    Tile(ByteRange),
    Leaf(ByteRange),
    Missing,
}

pub fn parse(bytes: &[u8], compression: Compression) -> Result<Vec<Entry>> {
    let data = decompress(bytes, compression)?;
    let mut reader = Varints {
        data: &data,
        position: 0,
    };
    let count = usize::try_from(reader.next()?)
        .map_err(|_| Error::Format("indice troppo grande".into()))?;
    let mut entries = vec![
        Entry {
            tile_id: 0,
            offset: 0,
            length: 0,
            run_length: 0
        };
        count
    ];

    let mut tile_id = 0;
    for entry in &mut entries {
        tile_id += reader.next()?;
        entry.tile_id = tile_id;
    }
    for entry in &mut entries {
        entry.run_length = u32::try_from(reader.next()?)
            .map_err(|_| Error::Format("ripetizione troppo grande".into()))?;
    }
    for entry in &mut entries {
        entry.length = reader.next()?;
    }
    for index in 0..count {
        let value = reader.next()?;
        entries[index].offset = match (value, index) {
            (0, 0) => return Err(Error::Format("prima voce senza posizione".into())),
            (0, _) => entries[index - 1].offset + entries[index - 1].length,
            (value, _) => value - 1,
        };
    }
    Ok(entries)
}

pub fn find(entries: &[Entry], tile_id: u64) -> Lookup {
    let after = entries.partition_point(|entry| entry.tile_id <= tile_id);
    let Some(entry) = after.checked_sub(1).map(|index| entries[index]) else {
        return Lookup::Missing;
    };
    let range = ByteRange::new(entry.offset, entry.length);
    if entry.run_length == 0 {
        Lookup::Leaf(range)
    } else if tile_id < entry.tile_id + u64::from(entry.run_length) {
        Lookup::Tile(range)
    } else {
        Lookup::Missing
    }
}

fn decompress(bytes: &[u8], compression: Compression) -> Result<Vec<u8>> {
    match compression {
        Compression::None => Ok(bytes.to_vec()),
        Compression::Gzip => {
            let mut data = Vec::new();
            GzDecoder::new(bytes)
                .read_to_end(&mut data)
                .map_err(|error| Error::Format(format!("indice compresso illeggibile: {error}")))?;
            Ok(data)
        }
    }
}

struct Varints<'a> {
    data: &'a [u8],
    position: usize,
}

impl Varints<'_> {
    fn next(&mut self) -> Result<u64> {
        let mut value = 0u64;
        for shift in (0..64).step_by(7) {
            let byte = *self
                .data
                .get(self.position)
                .ok_or_else(|| Error::Format("indice troncato".into()))?;
            self.position += 1;
            value |= u64::from(byte & 0x7f) << shift;
            if byte & 0x80 == 0 {
                return Ok(value);
            }
        }
        Err(Error::Format("numero troppo lungo nell'indice".into()))
    }
}

#[cfg(test)]
mod tests {
    use std::io::Write;

    use flate2::{Compression as Level, write::GzEncoder};

    use super::*;

    fn varint(mut value: u64, out: &mut Vec<u8>) {
        while value >= 0x80 {
            out.push((value as u8 & 0x7f) | 0x80);
            value >>= 7;
        }
        out.push(value as u8);
    }

    fn encode(entries: &[Entry]) -> Vec<u8> {
        let mut raw = Vec::new();
        varint(entries.len() as u64, &mut raw);
        let mut previous = 0;
        for entry in entries {
            varint(entry.tile_id - previous, &mut raw);
            previous = entry.tile_id;
        }
        entries
            .iter()
            .for_each(|entry| varint(u64::from(entry.run_length), &mut raw));
        entries
            .iter()
            .for_each(|entry| varint(entry.length, &mut raw));
        for (index, entry) in entries.iter().enumerate() {
            let contiguous =
                index > 0 && entry.offset == entries[index - 1].offset + entries[index - 1].length;
            varint(if contiguous { 0 } else { entry.offset + 1 }, &mut raw);
        }
        let mut encoder = GzEncoder::new(Vec::new(), Level::default());
        encoder.write_all(&raw).unwrap();
        encoder.finish().unwrap()
    }

    fn entries() -> Vec<Entry> {
        vec![
            Entry {
                tile_id: 5,
                offset: 0,
                length: 100,
                run_length: 1,
            },
            Entry {
                tile_id: 6,
                offset: 100,
                length: 50,
                run_length: 3,
            },
            Entry {
                tile_id: 20,
                offset: 9000,
                length: 300,
                run_length: 0,
            },
        ]
    }

    #[test]
    fn an_encoded_directory_is_read_back() {
        assert_eq!(
            parse(&encode(&entries()), Compression::Gzip).unwrap(),
            entries()
        );
    }

    #[test]
    fn tiles_runs_leaves_and_gaps_are_found() {
        let entries = entries();
        assert_eq!(find(&entries, 5), Lookup::Tile(ByteRange::new(0, 100)));
        assert_eq!(find(&entries, 8), Lookup::Tile(ByteRange::new(100, 50)));
        assert_eq!(find(&entries, 10), Lookup::Missing);
        assert_eq!(find(&entries, 25), Lookup::Leaf(ByteRange::new(9000, 300)));
        assert_eq!(find(&entries, 2), Lookup::Missing);
    }
}
