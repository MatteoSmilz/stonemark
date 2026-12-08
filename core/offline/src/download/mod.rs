pub mod estimate;
pub mod plan;
pub mod source;
pub mod whole_file;
pub mod zone_download;

use std::sync::atomic::{AtomicBool, Ordering};

use crate::error::{Error, Result};
use crate::local::mirror::Mirror;
use crate::ranges::ByteRange;
use source::RangeSource;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Progress {
    pub done: u64,
    pub total: u64,
}

pub fn download(
    source: &impl RangeSource,
    mirror: &mut Mirror,
    planned: &[ByteRange],
    cancel: &AtomicBool,
    on_progress: &mut dyn FnMut(Progress),
) -> Result<()> {
    let missing: Vec<ByteRange> = planned
        .iter()
        .flat_map(|&range| mirror.present().missing(range))
        .collect();
    let total: u64 = planned.iter().map(|range| range.len()).sum();
    let mut done = total - missing.iter().map(|range| range.len()).sum::<u64>();
    on_progress(Progress { done, total });

    for range in missing {
        if cancel.load(Ordering::Relaxed) {
            return Err(Error::Cancelled);
        }
        let bytes = source.read(range)?;
        mirror.write(range, &bytes)?;
        done += range.len();
        on_progress(Progress { done, total });
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use std::cell::Cell;
    use std::fs;

    use super::*;

    struct Memory {
        bytes: Vec<u8>,
        requests: Cell<usize>,
    }

    impl RangeSource for Memory {
        fn read(&self, range: ByteRange) -> Result<Vec<u8>> {
            self.requests.set(self.requests.get() + 1);
            Ok(self.bytes[range.start as usize..range.end as usize].to_vec())
        }
    }

    fn setup(name: &str) -> (Memory, Mirror) {
        let dir =
            std::env::temp_dir().join(format!("stonemark-download-{name}-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        let bytes: Vec<u8> = (0..=255).cycle().take(1000).collect();
        let mirror = Mirror::open(&dir.join("osm.pmtiles"), bytes.len() as u64).unwrap();
        (
            Memory {
                bytes,
                requests: Cell::new(0),
            },
            mirror,
        )
    }

    #[test]
    fn the_copy_has_the_same_bytes_and_resumes_without_downloading_again() {
        let (online, mut mirror) = setup("resume");
        let planned = [ByteRange::new(0, 100), ByteRange::new(500, 200)];
        let never = AtomicBool::new(false);

        download(&online, &mut mirror, &planned[..1], &never, &mut |_| {}).unwrap();
        let mut last = Progress { done: 0, total: 0 };
        download(&online, &mut mirror, &planned, &never, &mut |progress| {
            last = progress
        })
        .unwrap();

        assert_eq!(online.requests.get(), 2);
        assert_eq!(
            last,
            Progress {
                done: 300,
                total: 300
            }
        );
        for range in planned {
            let expected = &online.bytes[range.start as usize..range.end as usize];
            assert_eq!(mirror.read(range).unwrap().as_deref(), Some(expected));
        }
    }

    #[test]
    fn a_cancelled_download_stops_before_the_next_range() {
        let (online, mut mirror) = setup("cancel");
        let cancelled = AtomicBool::new(true);
        let result = download(
            &online,
            &mut mirror,
            &[ByteRange::new(0, 100)],
            &cancelled,
            &mut |_| {},
        );
        assert!(matches!(result, Err(Error::Cancelled)));
        assert_eq!(online.requests.get(), 0);
    }
}
