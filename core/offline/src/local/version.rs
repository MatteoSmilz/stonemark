use std::collections::BTreeSet;

use super::registry::Registry;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct VersionChoice {
    pub version: String,
    pub needs_update: bool,
    pub available_online: bool,
}

pub fn choose(registry: &Registry, latest: &str, available: &[String]) -> VersionChoice {
    let ids: BTreeSet<&str> = registry
        .zones()
        .iter()
        .map(|zone| zone.id.as_str())
        .collect();
    let zones_in = |version: &str| {
        registry
            .zones()
            .iter()
            .filter(|zone| zone.version == version)
            .count()
    };
    let complete = |version: &str| {
        ids.iter().all(|id| {
            registry
                .zones()
                .iter()
                .any(|zone| zone.id == *id && zone.version == version)
        })
    };

    let mut order: Vec<&str> = vec![latest];
    order.extend(
        available
            .iter()
            .map(String::as_str)
            .filter(|version| *version != latest),
    );
    let mut others: Vec<&str> = registry
        .versions()
        .into_iter()
        .filter(|version| !order.contains(version))
        .collect();
    others.reverse();
    order.extend(others);

    let version = order
        .iter()
        .copied()
        .find(|version| complete(version))
        .or_else(|| {
            order.iter().copied().max_by_key(|version| {
                (
                    zones_in(version),
                    std::cmp::Reverse(position(&order, version)),
                )
            })
        })
        .unwrap_or(latest);

    VersionChoice {
        version: version.to_owned(),
        needs_update: !complete(latest),
        available_online: version == latest || available.iter().any(|known| known == version),
    }
}

fn position(order: &[&str], version: &str) -> usize {
    order
        .iter()
        .position(|known| *known == version)
        .unwrap_or(usize::MAX)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::local::registry::ZoneEntry;

    fn registry(zones: &[(&str, &str)]) -> Registry {
        let mut registry = Registry::default();
        for &(id, version) in zones {
            registry.record(ZoneEntry {
                id: id.into(),
                name: id.into(),
                version: version.into(),
                downloaded_at: 0,
                size: 0,
                ..Default::default()
            });
        }
        registry
    }

    fn available(versions: &[&str]) -> Vec<String> {
        versions.iter().map(|&version| version.to_owned()).collect()
    }

    #[test]
    fn without_zones_the_latest_version_is_used() {
        let choice = choose(&registry(&[]), "b", &available(&["b", "a"]));
        assert_eq!(
            choice,
            VersionChoice {
                version: "b".into(),
                needs_update: false,
                available_online: true
            }
        );
    }

    #[test]
    fn zones_of_the_old_version_keep_it_until_they_are_updated() {
        let choice = choose(
            &registry(&[("aosta", "a"), ("piemonte", "a")]),
            "b",
            &available(&["b", "a"]),
        );
        assert_eq!(choice.version, "a");
        assert!(choice.needs_update && choice.available_online);
    }

    #[test]
    fn a_partly_updated_set_stays_on_the_old_version_until_all_zones_are_new() {
        let zones = registry(&[("aosta", "a"), ("piemonte", "a"), ("aosta", "b")]);
        assert_eq!(choose(&zones, "b", &available(&["b", "a"])).version, "a");
        let zones = registry(&[
            ("aosta", "a"),
            ("piemonte", "a"),
            ("aosta", "b"),
            ("piemonte", "b"),
        ]);
        let choice = choose(&zones, "b", &available(&["b", "a"]));
        assert_eq!(choice.version, "b");
        assert!(!choice.needs_update);
    }

    #[test]
    fn a_version_no_longer_published_is_kept_for_its_zones() {
        let choice = choose(&registry(&[("aosta", "a")]), "c", &available(&["c", "b"]));
        assert_eq!(choice.version, "a");
        assert!(choice.needs_update && !choice.available_online);
    }
}
