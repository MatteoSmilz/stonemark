use std::fs;
use std::path::Path;

use crate::pmtiles::tile::Tile;

pub fn write(path: &Path, tiles: &[(Tile, Vec<u8>)]) -> Vec<u8> {
    let mut sorted: Vec<(u64, &Vec<u8>)> =
        tiles.iter().map(|(tile, data)| (tile.id(), data)).collect();
    sorted.sort_by_key(|&(id, _)| id);

    let mut directory = Vec::new();
    varint(&mut directory, sorted.len() as u64);
    let mut previous = 0;
    for &(id, _) in &sorted {
        varint(&mut directory, id - previous);
        previous = id;
    }
    for _ in &sorted {
        varint(&mut directory, 1);
    }
    for (_, data) in &sorted {
        varint(&mut directory, data.len() as u64);
    }
    for index in 0..sorted.len() {
        varint(&mut directory, if index == 0 { 1 } else { 0 });
    }

    let tile_data: Vec<u8> = sorted
        .iter()
        .flat_map(|(_, data)| data.iter().copied())
        .collect();
    let metadata = b"{}";
    let root_offset = 127u64;
    let metadata_offset = root_offset + directory.len() as u64;
    let leaves_offset = metadata_offset + metadata.len() as u64;
    let tile_offset = leaves_offset;
    let zooms = tiles.iter().map(|(tile, _)| tile.z);

    let mut header = vec![0u8; 127];
    header[0..7].copy_from_slice(b"PMTiles");
    header[7] = 3;
    for (at, value) in [
        (8, root_offset),
        (16, directory.len() as u64),
        (24, metadata_offset),
        (32, metadata.len() as u64),
        (40, leaves_offset),
        (48, 0),
        (56, tile_offset),
        (64, tile_data.len() as u64),
        (72, sorted.len() as u64),
        (80, sorted.len() as u64),
        (88, sorted.len() as u64),
    ] {
        header[at..at + 8].copy_from_slice(&value.to_le_bytes());
    }
    header[96] = 1;
    header[97] = 1;
    header[98] = 1;
    header[99] = 1;
    header[100] = zooms.clone().min().unwrap_or(0);
    header[101] = zooms.max().unwrap_or(0);

    let mut file = header;
    file.extend(directory);
    file.extend_from_slice(metadata);
    file.extend(tile_data);
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent).unwrap();
    }
    fs::write(path, &file).unwrap();
    file
}

fn varint(out: &mut Vec<u8>, mut value: u64) {
    loop {
        let byte = (value & 0x7f) as u8;
        value >>= 7;
        if value == 0 {
            out.push(byte);
            return;
        }
        out.push(byte | 0x80);
    }
}
