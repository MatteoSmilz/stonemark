#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub struct ByteRange {
    pub start: u64,
    pub end: u64,
}

impl ByteRange {
    pub const fn new(start: u64, length: u64) -> Self {
        Self {
            start,
            end: start + length,
        }
    }

    pub const fn len(self) -> u64 {
        self.end - self.start
    }

    pub const fn is_empty(self) -> bool {
        self.start == self.end
    }

    pub const fn shifted(self, base: u64) -> Self {
        Self {
            start: self.start + base,
            end: self.end + base,
        }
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

#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct RangeSet {
    ranges: Vec<ByteRange>,
}

impl RangeSet {
    pub fn insert(&mut self, new: ByteRange) {
        if new.is_empty() {
            return;
        }
        let first = self.ranges.partition_point(|range| range.end < new.start);
        let last = self.ranges.partition_point(|range| range.start <= new.end);
        let mut merged = new;
        if first < last {
            merged.start = merged.start.min(self.ranges[first].start);
            merged.end = merged.end.max(self.ranges[last - 1].end);
        }
        self.ranges.splice(first..last, [merged]);
    }

    pub fn contains(&self, range: ByteRange) -> bool {
        if range.is_empty() {
            return true;
        }
        let after = self
            .ranges
            .partition_point(|present| present.start <= range.start);
        after > 0 && self.ranges[after - 1].end >= range.end
    }

    pub fn missing(&self, range: ByteRange) -> Vec<ByteRange> {
        let mut missing = Vec::new();
        let mut cursor = range.start;
        let first = self
            .ranges
            .partition_point(|present| present.end <= range.start);
        for present in self.ranges[first..]
            .iter()
            .take_while(|present| present.start < range.end)
        {
            if present.start > cursor {
                missing.push(ByteRange {
                    start: cursor,
                    end: present.start,
                });
            }
            cursor = cursor.max(present.end);
        }
        if cursor < range.end {
            missing.push(ByteRange {
                start: cursor,
                end: range.end,
            });
        }
        missing
    }

    pub fn total(&self) -> u64 {
        self.ranges.iter().map(|range| range.len()).sum()
    }

    pub fn iter(&self) -> impl Iterator<Item = &ByteRange> {
        self.ranges.iter()
    }

    pub fn to_text(&self) -> String {
        self.ranges
            .iter()
            .map(|range| format!("{} {}\n", range.start, range.end))
            .collect()
    }

    pub fn from_text(text: &str) -> Option<RangeSet> {
        let mut set = RangeSet::default();
        for line in text.lines().filter(|line| !line.trim().is_empty()) {
            let (start, end) = line.split_once(' ')?;
            let range = ByteRange {
                start: start.parse().ok()?,
                end: end.parse().ok()?,
            };
            if range.end < range.start {
                return None;
            }
            set.insert(range);
        }
        Some(set)
    }

    pub fn difference(&self, other: &RangeSet) -> Vec<ByteRange> {
        self.iter()
            .flat_map(|range| other.missing(*range))
            .collect()
    }

    pub fn intersection(&self, other: &RangeSet) -> RangeSet {
        let mut result = RangeSet::default();
        for range in self.iter() {
            let mut cursor = range.start;
            for gap in other.missing(*range) {
                if gap.start > cursor {
                    result.insert(ByteRange {
                        start: cursor,
                        end: gap.start,
                    });
                }
                cursor = gap.end;
            }
            if cursor < range.end {
                result.insert(ByteRange {
                    start: cursor,
                    end: range.end,
                });
            }
        }
        result
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn set(ranges: &[(u64, u64)]) -> RangeSet {
        let mut set = RangeSet::default();
        for &(start, end) in ranges {
            set.insert(ByteRange { start, end });
        }
        set
    }

    #[test]
    fn touching_and_overlapping_ranges_are_joined() {
        let set = set(&[(0, 10), (20, 30), (10, 20), (25, 40)]);
        assert_eq!(
            set.iter().copied().collect::<Vec<_>>(),
            vec![ByteRange { start: 0, end: 40 }]
        );
    }

    #[test]
    fn presence_and_missing_parts() {
        let set = set(&[(0, 10), (20, 30)]);
        assert!(set.contains(ByteRange { start: 2, end: 8 }));
        assert!(!set.contains(ByteRange { start: 5, end: 25 }));
        assert_eq!(
            set.missing(ByteRange { start: 5, end: 35 }),
            vec![
                ByteRange { start: 10, end: 20 },
                ByteRange { start: 30, end: 35 }
            ],
        );
    }

    #[test]
    fn a_set_survives_its_text_form() {
        let original = set(&[(0, 10), (100, 250)]);
        assert_eq!(RangeSet::from_text(&original.to_text()), Some(original));
        assert_eq!(RangeSet::from_text("10 5\n"), None);
    }

    #[test]
    fn close_ranges_are_merged_and_far_ones_are_not() {
        let ranges = vec![
            ByteRange::new(100, 10),
            ByteRange::new(0, 10),
            ByteRange::new(1000, 10),
        ];
        assert_eq!(
            merge(ranges, 100, 1_000_000),
            vec![
                ByteRange { start: 0, end: 110 },
                ByteRange {
                    start: 1000,
                    end: 1010
                }
            ],
        );
    }

    #[test]
    fn merged_ranges_stay_under_the_maximum_length() {
        let ranges = vec![ByteRange::new(0, 60), ByteRange::new(60, 60)];
        assert_eq!(
            merge(ranges, 100, 100),
            vec![ByteRange::new(0, 60), ByteRange::new(60, 60)]
        );
    }

    #[test]
    fn duplicates_and_overlaps_become_one_range() {
        let ranges = vec![
            ByteRange::new(0, 50),
            ByteRange::new(0, 50),
            ByteRange::new(20, 50),
        ];
        assert_eq!(
            merge(ranges, 0, 1_000),
            vec![ByteRange { start: 0, end: 70 }]
        );
    }

    #[test]
    fn difference_and_intersection_split_a_set_in_two() {
        let present = set(&[(0, 100), (200, 300)]);
        let keep = set(&[(50, 250)]);
        assert_eq!(
            present.difference(&keep),
            [
                ByteRange { start: 0, end: 50 },
                ByteRange {
                    start: 250,
                    end: 300
                }
            ]
        );
        assert_eq!(present.intersection(&keep), set(&[(50, 100), (200, 250)]));
    }
}
