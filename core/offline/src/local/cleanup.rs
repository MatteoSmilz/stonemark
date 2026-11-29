use std::collections::BTreeSet;
use std::fs;
use std::path::Path;

use super::registry::Registry;
use crate::error::Result;

pub fn cleanup(offline_root: &Path, in_use: &str, latest: &str) -> Result<Vec<String>> {
    let mut registry = Registry::load(offline_root)?;
    registry.remove_superseded(in_use);
    registry.save(offline_root)?;

    let mut keep: BTreeSet<String> = registry.versions().into_iter().map(str::to_owned).collect();
    keep.insert(in_use.to_owned());
    keep.insert(latest.to_owned());

    let mut removed = Vec::new();
    for entry in fs::read_dir(offline_root)? {
        let entry = entry?;
        let name = entry.file_name().to_string_lossy().into_owned();
        if entry.file_type()?.is_dir() && !keep.contains(&name) {
            fs::remove_dir_all(entry.path())?;
            removed.push(name);
        }
    }
    removed.sort();
    Ok(removed)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::local::registry::ZoneEntry;

    #[test]
    fn old_and_unknown_versions_are_removed_the_one_in_use_and_the_latest_are_kept() {
        let root = std::env::temp_dir().join(format!("stonemark-cleanup-{}", std::process::id()));
        let _ = fs::remove_dir_all(&root);
        for version in ["a", "b", "c", "prova"] {
            fs::create_dir_all(root.join(version)).unwrap();
        }
        let mut registry = Registry::default();
        for version in ["a", "b"] {
            registry.record(ZoneEntry {
                id: "aosta".into(),
                name: "Aosta".into(),
                version: version.into(),
                downloaded_at: 0,
                size: 0,
                ..Default::default()
            });
        }
        registry.save(&root).unwrap();

        let removed = cleanup(&root, "b", "c").unwrap();

        assert_eq!(removed, ["a", "prova"]);
        assert!(root.join("b").exists() && root.join("c").exists());
        assert_eq!(
            Registry::load(&root)
                .unwrap()
                .versions()
                .into_iter()
                .collect::<Vec<_>>(),
            ["b"]
        );
    }
}
