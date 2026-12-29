use jni::{objects::{JClass, JLongArray}, sys::{jint, jlong, jlongArray}, JNIEnv};
use std::collections::HashSet;
const KEEP: usize = 5;

/// state = [vị trí, id...]; dir: 1 tiến, -1 lùi, 0 giữ nguyên
fn step(state: &[i64], ids: &[i64], dir: i32, mut seed: u64) -> Vec<i64> {
    if ids.is_empty() { return vec![0]; }
    let alive: HashSet<i64> = ids.iter().copied().collect();
    let old = state.first().copied().unwrap_or(0).max(0) as usize;
    let (mut h, mut pos) = (Vec::new(), 0);
    for (i, id) in state.iter().skip(1).enumerate() {
        if alive.contains(id) {
            if i < old { pos += 1; }
            h.push(*id);
        }
    }
    if !h.is_empty() {
        pos = pos.min(h.len() - 1);
        if dir > 0 { pos += 1; }
        if dir < 0 { pos = pos.saturating_sub(1); }
    }
    while h.len() < pos + KEEP + 1 {
        let mut pick = ids[0];
        for _ in 0..32 {
            seed ^= seed << 13; seed ^= seed >> 7; seed ^= seed << 17;
            pick = ids[(seed % ids.len() as u64) as usize];
            let recent = if ids.len() > 11 { 11 } else { 1 };
            if !h.iter().rev().take(recent).any(|x| *x == pick) { break; }
        }
        h.push(pick);
    }
    h.truncate(pos + KEEP + 1);
    let cut = pos.saturating_sub(KEEP);
    let mut out = vec![(pos - cut) as i64];
    out.extend_from_slice(&h[cut..]);
    out
}

fn read(env: &mut JNIEnv, a: &JLongArray) -> Vec<i64> {
    let n = env.get_array_length(a).unwrap_or(0);
    let mut v = vec![0; n as usize];
    let _ = env.get_long_array_region(a, 0, &mut v);
    v
}

#[no_mangle]
pub extern "system" fn Java_com_rw_Core_step<'a>(mut env: JNIEnv<'a>, _: JClass<'a>,
    state: JLongArray<'a>, ids: JLongArray<'a>, dir: jint, seed: jlong) -> jlongArray {
    let s = read(&mut env, &state);
    let i = read(&mut env, &ids);
    let out = step(&s, &i, dir, (seed as u64) | 1);
    let Ok(a) = env.new_long_array(out.len() as i32) else { return std::ptr::null_mut() };
    let _ = env.set_long_array_region(&a, 0, &out);
    a.into_raw()
}
