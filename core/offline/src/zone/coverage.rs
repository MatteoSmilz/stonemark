use geo::{Contains, Intersects, MultiPolygon, Rect, coord};

use crate::pmtiles::tile::Tile;

pub fn tiles(zone: &MultiPolygon<f64>, min_zoom: u8, max_zoom: u8) -> Vec<Tile> {
    let mut found = Vec::new();
    visit(
        zone,
        Tile::new(0, 0, 0),
        false,
        min_zoom,
        max_zoom,
        &mut found,
    );
    found
}

fn visit(
    zone: &MultiPolygon<f64>,
    tile: Tile,
    mut inside: bool,
    min_zoom: u8,
    max_zoom: u8,
    found: &mut Vec<Tile>,
) {
    if !inside {
        let rect = rect(tile);
        if !zone.intersects(&rect) {
            return;
        }
        let polygon = rect.to_polygon();
        inside = zone.0.iter().any(|part| part.contains(&polygon));
    }
    if tile.z >= min_zoom {
        found.push(tile);
    }
    if tile.z < max_zoom {
        for child in tile.children() {
            visit(zone, child, inside, min_zoom, max_zoom, found);
        }
    }
}

fn rect(tile: Tile) -> Rect<f64> {
    let (west, south, east, north) = tile.bounds();
    Rect::new(coord! { x: west, y: south }, coord! { x: east, y: north })
}

#[cfg(test)]
mod tests {
    use super::*;
    use geo::polygon;

    fn square(west: f64, south: f64, east: f64, north: f64) -> MultiPolygon<f64> {
        MultiPolygon(vec![polygon![
            (x: west, y: south), (x: east, y: south), (x: east, y: north), (x: west, y: north),
        ]])
    }

    #[test]
    fn a_small_zone_around_aosta_includes_its_tile() {
        let tiles = tiles(&square(7.30, 45.72, 7.34, 45.76), 10, 10);
        assert_eq!(tiles, vec![Tile::new(10, 532, 365)]);
    }

    #[test]
    fn every_zoom_has_at_least_one_tile() {
        let tiles = tiles(&square(7.30, 45.72, 7.34, 45.76), 8, 14);
        for zoom in 8..=14 {
            assert!(tiles.iter().any(|tile| tile.z == zoom));
        }
    }
}
