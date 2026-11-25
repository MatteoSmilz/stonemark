use std::f64::consts::PI;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub struct Tile {
    pub z: u8,
    pub x: u32,
    pub y: u32,
}

impl Tile {
    pub const fn new(z: u8, x: u32, y: u32) -> Self {
        Self { z, x, y }
    }

    pub fn id(self) -> u64 {
        let previous_zooms = ((1u64 << (2 * u64::from(self.z))) - 1) / 3;
        previous_zooms + hilbert_index(1u64 << self.z, u64::from(self.x), u64::from(self.y))
    }

    pub fn children(self) -> [Tile; 4] {
        let (z, x, y) = (self.z + 1, self.x * 2, self.y * 2);
        [
            Tile::new(z, x, y),
            Tile::new(z, x + 1, y),
            Tile::new(z, x, y + 1),
            Tile::new(z, x + 1, y + 1),
        ]
    }

    pub fn bounds(self) -> (f64, f64, f64, f64) {
        let n = f64::from(1u32 << self.z);
        let longitude = |x: f64| x / n * 360.0 - 180.0;
        let latitude = |y: f64| (PI * (1.0 - 2.0 * y / n)).sinh().atan().to_degrees();
        let (x, y) = (f64::from(self.x), f64::from(self.y));
        (
            longitude(x),
            latitude(y + 1.0),
            longitude(x + 1.0),
            latitude(y),
        )
    }
}

fn hilbert_index(n: u64, mut x: u64, mut y: u64) -> u64 {
    let mut index = 0;
    let mut s = n / 2;
    while s > 0 {
        let rx = u64::from(x & s > 0);
        let ry = u64::from(y & s > 0);
        index += s * s * ((3 * rx) ^ ry);
        if ry == 0 {
            if rx == 1 {
                x = n - 1 - x;
                y = n - 1 - y;
            }
            std::mem::swap(&mut x, &mut y);
        }
        s /= 2;
    }
    index
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ids_follow_the_pmtiles_specification() {
        assert_eq!(Tile::new(0, 0, 0).id(), 0);
        assert_eq!(Tile::new(1, 0, 0).id(), 1);
        assert_eq!(Tile::new(1, 0, 1).id(), 2);
        assert_eq!(Tile::new(1, 1, 1).id(), 3);
        assert_eq!(Tile::new(1, 1, 0).id(), 4);
        assert_eq!(Tile::new(2, 0, 0).id(), 5);
        assert_eq!(Tile::new(3, 0, 0).id(), 21);
        assert_eq!(Tile::new(3, 7, 7).id(), 63);
    }

    #[test]
    fn the_tile_of_aosta_contains_aosta() {
        let (west, south, east, north) = Tile::new(10, 532, 365).bounds();
        assert!(west < 7.32 && 7.32 < east && south < 45.74 && 45.74 < north);
    }
}
