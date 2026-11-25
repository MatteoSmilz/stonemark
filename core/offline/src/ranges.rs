#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub struct ByteRange {
    pub start: u64,
    pub end: u64,
}

impl ByteRange {
    pub const fn new(start: u64, length: u64) -> Self {
        Self { start, end: start + length }
    }

    pub const fn len(self) -> u64 {
        self.end - self.start
    }

    pub const fn is_empty(self) -> bool {
        self.start == self.end
    }

    pub const fn shifted(self, base: u64) -> Self {
        Self { start: self.start + base, end: self.end + base }
    }
}

pub fn merge(mut ranges: Vec<ByteRange>, max_gap: u64, max_length: u64) -> Vec<ByteRange> {
    ranges.retain(|range| !range.is_empty());
    ranges.sort_unstable();
    let mut merged: Vec<ByteRange> = Vec::with_capacity(ranges.len());
    for range in ranges {
        if let Some(last) = merged.last_mut() {
            let close = range.start <= last.end + max_gap;
            let small = range.end.max(last.end) - last.start <= max_length;
            if close && small {
                last.end = last.end.max(range.end);
                continue;
            }
        }
        merged.push(range);
    }
    merged
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn close_ranges_are_merged_and_far_ones_are_not() {
        let ranges = vec![ByteRange::new(100, 10), ByteRange::new(0, 10), ByteRange::new(1000, 10)];
        assert_eq!(
            merge(ranges, 100, 1_000_000),
            vec![ByteRange { start: 0, end: 110 }, ByteRange { start: 1000, end: 1010 }],
        );
    }

    #[test]
    fn merged_ranges_stay_under_the_maximum_length() {
        let ranges = vec![ByteRange::new(0, 60), ByteRange::new(60, 60)];
        assert_eq!(merge(ranges, 100, 100), vec![ByteRange::new(0, 60), ByteRange::new(60, 60)]);
    }

    #[test]
    fn duplicates_and_overlaps_become_one_range() {
        let ranges = vec![ByteRange::new(0, 50), ByteRange::new(0, 50), ByteRange::new(20, 50)];
        assert_eq!(merge(ranges, 0, 1_000), vec![ByteRange { start: 0, end: 70 }]);
    }
}