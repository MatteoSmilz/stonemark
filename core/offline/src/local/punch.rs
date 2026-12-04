use std::fs::File;
use std::io;

use crate::ranges::ByteRange;

pub fn punch_hole(file: &File, range: ByteRange) -> io::Result<bool> {
    if range.is_empty() {
        return Ok(true);
    }
    platform::punch(file, range)
}

#[cfg(any(target_os = "linux", target_os = "android"))]
mod platform {
    use std::fs::File;
    use std::io;
    use std::os::fd::AsRawFd;

    use crate::ranges::ByteRange;

    pub fn punch(file: &File, range: ByteRange) -> io::Result<bool> {
        let result = unsafe {
            libc::fallocate(
                file.as_raw_fd(),
                libc::FALLOC_FL_PUNCH_HOLE | libc::FALLOC_FL_KEEP_SIZE,
                range.start as libc::off_t,
                range.len() as libc::off_t,
            )
        };
        if result == 0 {
            return Ok(true);
        }
        let error = io::Error::last_os_error();
        match error.raw_os_error() {
            Some(libc::EOPNOTSUPP | libc::ENOSYS) => Ok(false),
            _ => Err(error),
        }
    }
}

#[cfg(target_vendor = "apple")]
mod platform {
    use std::fs::File;
    use std::io;
    use std::os::fd::AsRawFd;

    use crate::ranges::ByteRange;

    const BLOCK: u64 = 4096;

    pub fn punch(file: &File, range: ByteRange) -> io::Result<bool> {
        let start = range.start.div_ceil(BLOCK) * BLOCK;
        let end = range.end / BLOCK * BLOCK;
        if start >= end {
            return Ok(true);
        }
        let args = libc::fpunchhole_t {
            fp_flags: 0,
            reserved: 0,
            fp_offset: start as libc::off_t,
            fp_length: (end - start) as libc::off_t,
        };
        let result = unsafe { libc::fcntl(file.as_raw_fd(), libc::F_PUNCHHOLE, &args) };
        if result == 0 {
            return Ok(true);
        }
        let error = io::Error::last_os_error();
        match error.raw_os_error() {
            Some(libc::ENOTSUP) => Ok(false),
            _ => Err(error),
        }
    }
}

#[cfg(not(any(target_os = "linux", target_os = "android", target_vendor = "apple")))]
mod platform {
    use std::fs::File;
    use std::io;

    use crate::ranges::ByteRange;

    pub fn punch(_file: &File, _range: ByteRange) -> io::Result<bool> {
        Ok(false)
    }
}

#[cfg(test)]
mod tests {
    use std::fs::OpenOptions;
    use std::os::unix::fs::FileExt;

    use super::*;

    #[test]
    fn a_punched_piece_reads_as_zeros_and_the_file_keeps_its_size() {
        let path = std::env::temp_dir().join(format!("stonemark-punch-{}", std::process::id()));
        let file = OpenOptions::new()
            .read(true)
            .write(true)
            .create(true)
            .truncate(true)
            .open(&path)
            .unwrap();
        file.write_all_at(&[7u8; 3 * 4096], 0).unwrap();

        let punched = punch_hole(&file, ByteRange::new(4096, 4096)).unwrap();

        let mut middle = [1u8; 4096];
        file.read_exact_at(&mut middle, 4096).unwrap();
        let mut first = [0u8; 4096];
        file.read_exact_at(&mut first, 0).unwrap();
        if punched {
            assert!(middle.iter().all(|&byte| byte == 0));
        }
        assert!(first.iter().all(|&byte| byte == 7));
        assert_eq!(file.metadata().unwrap().len(), 3 * 4096);
    }
}
