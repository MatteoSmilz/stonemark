use super::distance::Step;
use super::thresholds::MOVING_SPEED_MPS;

pub fn is_moving(step: &Step) -> bool {
    let seconds = (step.to_ms - step.from_ms) as f64 / 1000.0;
    seconds > 0.0 && step.meters / seconds >= MOVING_SPEED_MPS
}

pub fn moving_ms(steps: &[Step]) -> i64 {
    steps
        .iter()
        .filter(|step| is_moving(step))
        .map(|step| step.to_ms - step.from_ms)
        .sum()
}
