pub const MAX_ACCURACY_M: f64 = 30.0;

pub const MAX_SPEED_MPS: f64 = 50.0;

pub const MAX_REJECTED_IN_A_ROW: usize = 5;

pub const MIN_STEP_M: f64 = 5.0;

pub const STEP_ACCURACY_FACTOR: f64 = 0.5;

pub const MOVING_SPEED_MPS: f64 = 0.3;

pub const GPS_ELEVATION_THRESHOLD_M: f64 = 10.0;

pub const ELEVATION_MEDIAN_WINDOW: usize = 5;

pub const SMOOTHING_HALF_WINDOW_MS: i64 = 5_000;

pub const MAX_FALSE_START_MS: i64 = 120_000;

pub const TERRAIN_ELEVATION_THRESHOLD_M: f64 = 5.0;

pub const OFFSET_WINDOW_MS: i64 = 20 * 60 * 1000;

pub const BAROMETER_ELEVATION_THRESHOLD_M: f64 = 3.0;

pub const OFFSET_STEP_MS: i64 = 60_000;

pub const MAX_PRESSURE_GAP_MS: i64 = 30_000;

pub const MAX_VERTICAL_SPEED_MPS: f64 = 15.0;

pub const MIN_STOP_MS: i64 = 120_000;

pub const MIN_RATE_MS: i64 = 300_000;

pub const SPLIT_M: f64 = 1000.0;
pub const MIN_LAST_SPLIT_M: f64 = 100.0;

pub const STANDARD_FLAT_KM_PER_H: f64 = 4.0;
pub const STANDARD_ASCENT_M_PER_H: f64 = 300.0;
pub const STANDARD_DESCENT_M_PER_H: f64 = 500.0;

pub const DRIVING_MIN_MINUTES: usize = 5;
pub const DRIVING_SPEED_MPS: f64 = 25.0 / 3.6;

pub const WALKING_WINDOW_MINUTES: usize = 6;
pub const WALKING_MIN_MINUTES: usize = 5;
pub const WALKING_MIN_DISPLACEMENT_M: f64 = 150.0;

pub const WALKING_MINUTE_M: f64 = 20.0;
pub const WALKING_MAX_MPS: f64 = 12.0 / 3.6;

pub const STOPPED_AFTER_MS: i64 = 60_000;

pub const GRADE_MIN_DISTANCE_M: f64 = 100.0;
