use std::collections::BTreeSet;
use std::fs;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

use serde::{Deserialize, Serialize};

use crate::error::{Error, Result};

pub const FILE_NAME: &str = "zones.json";
const SCHEMA: u32 = 2;
const OLDEST_SCHEMA: u32 = 1;

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum ZoneKind {
    #[default]
    Region,
    Group,
    Area,
    Overview,
}

#[derive(Clone, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct ZoneEntry {
    pub id: String,
    pub name: String,
    pub version: String,
    pub downloaded_at: u64,
    pub size: u64,
    #[serde(default)]
    pub kind: ZoneKind,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub boundary: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub max_zoom: Option<u8>,
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub search: Vec<String>,
}

impl ZoneEntry {
    pub fn search_files(&self) -> Vec<String> {
        if self.search.is_empty() {
            vec![format!("{}.sqlite", self.id)]
        } else {
            self.search.clone()
        }
    }
}

#[derive(Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Registry {
    schema: u32,
    zones: Vec<ZoneEntry>,
}

impl Default for Registry {
    fn default() -> Self {
        Registry {
            schema: SCHEMA,
            zones: Vec::new(),
        }
    }
}

impl Registry {
    pub fn path(offline_root: &Path) -> PathBuf {
        offline_root.join(FILE_NAME)
    }

    pub fn load(offline_root: &Path) -> Result<Registry> {
        let path = Self::path(offline_root);
        if !path.exists() {
            return Ok(Registry::default());
        }
        let mut registry: Registry = serde_json::from_str(&fs::read_to_string(&path)?)
            .map_err(|error| Error::Format(format!("{}: {error}", path.display())))?;
        if !(OLDEST_SCHEMA..=SCHEMA).contains(&registry.schema) {
            return Err(Error::Format(format!(
                "registro in formato {}, atteso {SCHEMA}",
                registry.schema
            )));
        }
        registry.schema = SCHEMA;
        Ok(registry)
    }

    pub fn save(&self, offline_root: &Path) -> Result<()> {
        fs::create_dir_all(offline_root)?;
        let path = Self::path(offline_root);
        let temporary = path.with_extension("tmp.json");
        let text =
            serde_json::to_string_pretty(self).map_err(|error| Error::Format(error.to_string()))?;
        fs::write(&temporary, text)?;
        fs::rename(&temporary, &path)?;
        Ok(())
    }

    pub fn record(&mut self, entry: ZoneEntry) {
        self.zones
            .retain(|zone| !(zone.id == entry.id && zone.version == entry.version));
        self.zones.push(entry);
        self.zones
            .sort_by(|a, b| (&a.id, &a.version).cmp(&(&b.id, &b.version)));
    }

    pub fn remove_zone(&mut self, id: &str) {
        self.zones.retain(|zone| zone.id != id);
    }

    pub fn remove_version(&mut self, version: &str) {
        self.zones.retain(|zone| zone.version != version);
    }

    pub fn zones(&self) -> &[ZoneEntry] {
        &self.zones
    }

    pub fn versions(&self) -> BTreeSet<&str> {
        self.zones
            .iter()
            .map(|zone| zone.version.as_str())
            .collect()
    }

    pub fn remove_superseded(&mut self, in_use: &str) {
        let current: BTreeSet<String> = self
            .zones
            .iter()
            .filter(|zone| zone.version == in_use)
            .map(|zone| zone.id.clone())
            .collect();
        self.zones
            .retain(|zone| zone.version == in_use || !current.contains(&zone.id));
    }
}

pub fn now() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_or(0, |elapsed| elapsed.as_secs())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn entry(id: &str, version: &str) -> ZoneEntry {
        ZoneEntry {
            id: id.into(),
            name: id.into(),
            version: version.into(),
            downloaded_at: 1,
            size: 10,
            ..Default::default()
        }
    }

    #[test]
    fn a_zone_can_be_in_two_versions_and_is_replaced_in_the_same_one() {
        let mut registry = Registry::default();
        registry.record(entry("valle-d-aosta", "a"));
        registry.record(entry("valle-d-aosta", "b"));
        registry.record(ZoneEntry {
            size: 20,
            ..entry("valle-d-aosta", "b")
        });
        assert_eq!(registry.zones().len(), 2);
        assert_eq!(registry.zones()[1].size, 20);
        assert_eq!(
            registry.versions().into_iter().collect::<Vec<_>>(),
            ["a", "b"]
        );
    }

    #[test]
    fn the_registry_survives_saving_and_a_missing_one_is_empty() {
        let dir = std::env::temp_dir().join(format!("stonemark-registry-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        assert_eq!(Registry::load(&dir).unwrap(), Registry::default());

        let mut registry = Registry::default();
        registry.record(entry("piemonte", "a"));
        registry.save(&dir).unwrap();
        assert_eq!(Registry::load(&dir).unwrap(), registry);
    }

    #[test]
    fn after_the_switch_the_old_entries_of_updated_zones_go_away() {
        let mut registry = Registry::default();
        registry.record(entry("aosta", "a"));
        registry.record(entry("aosta", "b"));
        registry.record(entry("piemonte", "a"));
        registry.remove_superseded("b");
        let left: Vec<(&str, &str)> = registry
            .zones()
            .iter()
            .map(|zone| (zone.id.as_str(), zone.version.as_str()))
            .collect();
        assert_eq!(left, [("aosta", "b"), ("piemonte", "a")]);
    }

    #[test]
    fn a_registry_of_the_first_format_is_read_as_regions_with_every_zoom() {
        let dir =
            std::env::temp_dir().join(format!("stonemark-registry-v1-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(&dir).unwrap();
        fs::write(
            dir.join(FILE_NAME),
            r#"{"schema":1,"zones":[{"id":"valle-d-aosta","name":"Valle d'Aosta","version":"a","downloaded_at":1,"size":10}]}"#,
        )
        .unwrap();

        let registry = Registry::load(&dir).unwrap();

        let zone = &registry.zones()[0];
        assert_eq!(
            (zone.kind, zone.boundary.as_deref(), zone.max_zoom),
            (ZoneKind::Region, None, None)
        );
        assert_eq!(registry.schema, SCHEMA);
    }

    #[test]
    fn older_entries_use_the_search_index_named_after_the_zone() {
        let old = ZoneEntry {
            id: "piemonte".into(),
            ..Default::default()
        };
        let new = ZoneEntry {
            id: "grigne".into(),
            search: vec!["lombardia.sqlite".into()],
            ..Default::default()
        };
        assert_eq!(old.search_files(), ["piemonte.sqlite"]);
        assert_eq!(new.search_files(), ["lombardia.sqlite"]);
    }
}
