use geo::{Coord, LineString, MultiPolygon, Polygon};
use serde_json::Value;

use crate::error::{Error, Result};

pub fn from_geojson(value: &Value) -> Result<MultiPolygon<f64>> {
    let coordinates = &value["coordinates"];
    match value["type"].as_str() {
        Some("Polygon") => Ok(MultiPolygon(vec![polygon(coordinates)?])),
        Some("MultiPolygon") => array(coordinates, "MultiPolygon")?
            .iter()
            .map(polygon)
            .collect::<Result<Vec<_>>>()
            .map(MultiPolygon),
        other => Err(Error::Zone(format!("confine di tipo inatteso: {other:?}"))),
    }
}

fn polygon(value: &Value) -> Result<Polygon<f64>> {
    let mut rings = array(value, "poligono")?.iter().map(ring);
    let exterior = rings
        .next()
        .ok_or_else(|| Error::Zone("poligono senza contorno".into()))??;
    let interiors = rings.collect::<Result<Vec<_>>>()?;
    Ok(Polygon::new(exterior, interiors))
}

fn ring(value: &Value) -> Result<LineString<f64>> {
    array(value, "anello")?
        .iter()
        .map(|point| match (point[0].as_f64(), point[1].as_f64()) {
            (Some(x), Some(y)) => Ok(Coord { x, y }),
            _ => Err(Error::Zone(format!("punto non valido: {point}"))),
        })
        .collect::<Result<Vec<_>>>()
        .map(LineString::from)
}

fn array<'a>(value: &'a Value, what: &str) -> Result<&'a Vec<Value>> {
    value
        .as_array()
        .ok_or_else(|| Error::Zone(format!("{what}: atteso un elenco")))
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    #[test]
    fn a_polygon_becomes_a_one_part_zone() {
        let value = json!({
            "type": "Polygon",
            "coordinates": [[[7.0, 45.0], [8.0, 45.0], [8.0, 46.0], [7.0, 46.0], [7.0, 45.0]]],
        });
        let zone = from_geojson(&value).unwrap();
        assert_eq!(zone.0.len(), 1);
        assert_eq!(zone.0[0].exterior().0.len(), 5);
    }

    #[test]
    fn a_multipolygon_keeps_its_parts() {
        let square = json!([[[0.0, 0.0], [1.0, 0.0], [1.0, 1.0], [0.0, 0.0]]]);
        let value = json!({ "type": "MultiPolygon", "coordinates": [square.clone(), square] });
        assert_eq!(from_geojson(&value).unwrap().0.len(), 2);
    }

    #[test]
    fn other_geometries_are_rejected() {
        assert!(from_geojson(&json!({ "type": "Point", "coordinates": [7.0, 45.0] })).is_err());
    }
}
