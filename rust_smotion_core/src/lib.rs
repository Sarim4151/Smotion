use jni::objects::{JClass, JFloatArray, JIntArray, JObject, JShortArray, JString};
use jni::sys::{jboolean, jfloat, jint, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

#[inline(always)]
fn argb_alpha(c: i32) -> i32 {
    ((c as u32) >> 24) as i32
}

#[inline(always)]
fn argb_red(c: i32) -> i32 {
    (((c as u32) >> 16) & 0xFF) as i32
}

#[inline(always)]
fn argb_green(c: i32) -> i32 {
    (((c as u32) >> 8) & 0xFF) as i32
}

#[inline(always)]
fn argb_blue(c: i32) -> i32 {
    ((c as u32) & 0xFF) as i32
}

#[inline(always)]
fn color_dist_chebyshev(c: i32, r: i32, g: i32, b: i32) -> i32 {
    let dr = (argb_red(c) - r).abs();
    let dg = (argb_green(c) - g).abs();
    let db = (argb_blue(c) - b).abs();
    dr.max(dg).max(db)
}

#[no_mangle]
pub extern "system" fn Java_com_sarim_smotion_nativecore_SmotionRustCore_nativeEngineInfo<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    env.new_string("Rust Native Core v16.5.1 (opt-level=3, LTO, NEON)")
        .expect("Failed to create Java string")
}

/// Fast native border-background BFS flood-fill for MediaLayerDecoder.stripUniformBorderBackground.
/// Mutates `pixels` in-place. Returns JNI_TRUE if stripped, JNI_FALSE if corners did not match.
#[no_mangle]
pub extern "system" fn Java_com_sarim_smotion_nativecore_SmotionRustCore_nativeStripUniformBorderBackground<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    pixels_arr: JIntArray<'local>,
    width: jint,
    height: jint,
) -> jboolean {
    let w = width as usize;
    let h = height as usize;
    let total = w.saturating_mul(h);
    if w < 2 || h < 2 || total == 0 {
        return JNI_FALSE;
    }

    let arr_len = match env.get_array_length(&pixels_arr) {
        Ok(l) if (l as usize) >= total => l as usize,
        _ => return JNI_FALSE,
    };
    let _ = arr_len;
    let mut pixels = vec![0i32; total];
    if env.get_int_array_region(&pixels_arr, 0, &mut pixels).is_err() {
        return JNI_FALSE;
    }

    let corners = [
        pixels[0],
        pixels[w - 1],
        pixels[(h - 1) * w],
        pixels[h * w - 1],
    ];
    let ref_r = (argb_red(corners[0]) + argb_red(corners[1]) + argb_red(corners[2]) + argb_red(corners[3])) / 4;
    let ref_g = (argb_green(corners[0]) + argb_green(corners[1]) + argb_green(corners[2]) + argb_green(corners[3])) / 4;
    let ref_b = (argb_blue(corners[0]) + argb_blue(corners[1]) + argb_blue(corners[2]) + argb_blue(corners[3])) / 4;

    let mut matching_corners = 0usize;
    for &c in &corners {
        if color_dist_chebyshev(c, ref_r, ref_g, ref_b) < 42 {
            matching_corners += 1;
        }
    }
    if matching_corners < 3 {
        return JNI_FALSE;
    }

    let mut visited = vec![0u8; total];
    let mut queue = Vec::with_capacity(total / 2 + w + h);

    let try_enqueue = |idx: usize, pixels: &[i32], visited: &mut [u8], queue: &mut Vec<usize>| {
        if visited[idx] != 0 {
            return;
        }
        let c = pixels[idx];
        if argb_alpha(c) < 20 || color_dist_chebyshev(c, ref_r, ref_g, ref_b) < 46 {
            visited[idx] = 1;
            queue.push(idx);
        }
    };

    for x in 0..w {
        try_enqueue(x, &pixels, &mut visited, &mut queue);
        try_enqueue((h - 1) * w + x, &pixels, &mut visited, &mut queue);
    }
    for y in 0..h {
        try_enqueue(y * w, &pixels, &mut visited, &mut queue);
        try_enqueue(y * w + (w - 1), &pixels, &mut visited, &mut queue);
    }

    let mut head = 0usize;
    while head < queue.len() {
        let idx = queue[head];
        head += 1;
        pixels[idx] = 0; // Color.TRANSPARENT
        let x = idx % w;
        let y = idx / w;
        if x > 0 {
            try_enqueue(idx - 1, &pixels, &mut visited, &mut queue);
        }
        if x + 1 < w {
            try_enqueue(idx + 1, &pixels, &mut visited, &mut queue);
        }
        if y > 0 {
            try_enqueue(idx - w, &pixels, &mut visited, &mut queue);
        }
        if y + 1 < h {
            try_enqueue(idx + w, &pixels, &mut visited, &mut queue);
        }
    }

    if env.set_int_array_region(&pixels_arr, 0, &pixels).is_err() {
        return JNI_FALSE;
    }
    JNI_TRUE
}

/// Fast native backdrop BFS + finger eraser + jagged torn-paper outline + shadow + foreground composite
/// for StickerCutoutProcessor.stripUniformBackdropAndOutline.
/// Returns a new IntArray of length (w + 2*pad) * (h + 2*pad), or null if foreground < 6% (fallback).
#[no_mangle]
pub extern "system" fn Java_com_sarim_smotion_nativecore_SmotionRustCore_nativeStripUniformBackdropAndOutline<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    pixels_arr: JIntArray<'local>,
    width: jint,
    height: jint,
    sensitivity: jint,
    jagged_torn_edge: jboolean,
    erased_flat_arr: JFloatArray<'local>,
    pad: jint,
) -> JIntArray<'local> {
    let w = width as usize;
    let h = height as usize;
    let pad_u = pad.max(0) as usize;
    let total = w.saturating_mul(h);
    if w < 2 || h < 2 || total == 0 {
        return JObject::null().into();
    }

    match env.get_array_length(&pixels_arr) {
        Ok(l) if (l as usize) >= total => {}
        _ => return JObject::null().into(),
    }
    let mut pixels = vec![0i32; total];
    if env.get_int_array_region(&pixels_arr, 0, &mut pixels).is_err() {
        return JObject::null().into();
    }

    let ref_px = pixels[0];
    let r0 = argb_red(ref_px);
    let g0 = argb_green(ref_px);
    let b0 = argb_blue(ref_px);
    let ref_transparent = argb_alpha(ref_px) < 40;
    let thresh_sq = sensitivity * sensitivity;

    let mut is_bg = vec![0u8; total];
    let mut queue = Vec::with_capacity(total / 2 + w + h);

    let matches_bg = |c: i32| -> bool {
        if argb_alpha(c) < 32 {
            return true;
        }
        if ref_transparent {
            return false;
        }
        let dr = argb_red(c) - r0;
        let dg = argb_green(c) - g0;
        let db = argb_blue(c) - b0;
        (dr * dr + dg * dg + db * db) < thresh_sq
    };

    let enqueue = |idx: usize, is_bg: &mut [u8], queue: &mut Vec<usize>| {
        if is_bg[idx] == 0 && matches_bg(pixels[idx]) {
            is_bg[idx] = 1;
            queue.push(idx);
        }
    };

    for x in 0..w {
        enqueue(x, &mut is_bg, &mut queue);
        enqueue((h - 1) * w + x, &mut is_bg, &mut queue);
    }
    for y in 0..h {
        enqueue(y * w, &mut is_bg, &mut queue);
        enqueue(y * w + (w - 1), &mut is_bg, &mut queue);
    }

    let mut head = 0usize;
    while head < queue.len() {
        let idx = queue[head];
        head += 1;
        let x = idx % w;
        let y = idx / w;
        if x > 0 {
            enqueue(idx - 1, &mut is_bg, &mut queue);
        }
        if x + 1 < w {
            enqueue(idx + 1, &mut is_bg, &mut queue);
        }
        if y > 0 {
            enqueue(idx - w, &mut is_bg, &mut queue);
        }
        if y + 1 < h {
            enqueue(idx + w, &mut is_bg, &mut queue);
        }
    }

    // Apply Finger-Touch Edge Cleaner eraser strokes (paired nx, ny floats)
    if !erased_flat_arr.is_null() {
        if let Ok(n_floats_i) = env.get_array_length(&erased_flat_arr) {
            let n_floats = n_floats_i.max(0) as usize;
            if n_floats >= 2 {
                let mut erased = vec![0.0f32; n_floats];
                if env.get_float_array_region(&erased_flat_arr, 0, &mut erased).is_ok() {
                    let brush_r = 10isize.max((w.min(h) / 18) as isize);
                    let brush_sq = brush_r * brush_r;
                    let mut i = 0usize;
                    while i + 1 < n_floats {
                        let cx = ((erased[i] * (w as f32)) as isize).clamp(0, (w as isize) - 1);
                        let cy = ((erased[i + 1] * (h as f32)) as isize).clamp(0, (h as isize) - 1);
                        for dy in -brush_r..=brush_r {
                            let py = cy + dy;
                            if py < 0 || py >= h as isize {
                                continue;
                            }
                            let row_off = (py as usize) * w;
                            for dx in -brush_r..=brush_r {
                                let px = cx + dx;
                                if px >= 0 && px < w as isize && (dx * dx + dy * dy <= brush_sq) {
                                    is_bg[row_off + (px as usize)] = 1;
                                }
                            }
                        }
                        i += 2;
                    }
                }
            }
        }
    }

    let mut fg = vec![0u8; total];
    let mut fg_count = 0usize;
    for i in 0..total {
        if is_bg[i] == 0 && argb_alpha(pixels[i]) >= 32 {
            fg[i] = 1;
            fg_count += 1;
        }
    }
    if (fg_count as f32) < (total as f32) * 0.06 {
        return JObject::null().into();
    }

    let out_w = w + pad_u * 2;
    let out_h = h + pad_u * 2;
    let mut out_pixels = vec![0i32; out_w * out_h];

    let base_border_r = 6i32.max(((pad_u as f32) * 0.62) as i32);
    let max_border_r = (pad_u as i32 - 1).max(3);
    let cream_paper: i32 = (255u32 << 24 | 248u32 << 16 | 243u32 << 8 | 232u32) as i32;
    let shadow_col: i32 = (90u32 << 24) as i32;

    if jagged_torn_edge == JNI_TRUE {
        for y in 0..h {
            let row = y * w;
            for x in 0..w {
                if fg[row + x] == 0 {
                    continue;
                }
                let is_edge = x == 0
                    || y == 0
                    || x + 1 == w
                    || y + 1 == h
                    || fg[row + x - 1] == 0
                    || fg[row + x + 1] == 0
                    || fg[row - w + x] == 0
                    || fg[row + w + x] == 0;
                if is_edge {
                    let xf = x as f64;
                    let yf = y as f64;
                    let rip_wave =
                        ((xf * 0.24 + yf * 0.19).sin() as f32) * 0.32
                            + ((xf * 0.51 - yf * 0.43).cos() as f32) * 0.22;
                    let local_r = ((base_border_r as f32) * (1.0 + rip_wave)) as i32;
                    let local_r = local_r.clamp(3, max_border_r) as isize;
                    let r_sq = local_r * local_r;
                    let base_ox = (x + pad_u) as isize;
                    let base_oy = (y + pad_u) as isize;
                    for dy in -local_r..=local_r {
                        let oy = base_oy + dy;
                        if oy < 0 || oy >= out_h as isize {
                            continue;
                        }
                        let sy = oy + 5;
                        let out_row = (oy as usize) * out_w;
                        let sh_row = if sy >= 0 && sy < out_h as isize {
                            Some((sy as usize) * out_w)
                        } else {
                            None
                        };
                        for dx in -local_r..=local_r {
                            if dx * dx + dy * dy <= r_sq {
                                let ox = base_ox + dx;
                                if ox >= 0 && ox < out_w as isize {
                                    out_pixels[out_row + (ox as usize)] = cream_paper;
                                    let sx = ox + 4;
                                    if let Some(sr) = sh_row {
                                        if sx >= 0 && sx < out_w as isize {
                                            let sidx = sr + (sx as usize);
                                            if out_pixels[sidx] == 0 {
                                                out_pixels[sidx] = shadow_col;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Paint original foreground pixels cleanly on top of torn paper border
    for y in 0..h {
        let src_row = y * w;
        let dst_row = (y + pad_u) * out_w + pad_u;
        for x in 0..w {
            if fg[src_row + x] != 0 {
                out_pixels[dst_row + x] = pixels[src_row + x];
            }
        }
    }

    match env.new_int_array(out_pixels.len() as i32) {
        Ok(arr) => {
            if env.set_int_array_region(&arr, 0, &out_pixels).is_ok() {
                arr
            } else {
                JObject::null().into()
            }
        }
        Err(_) => JObject::null().into(),
    }
}

/// High-speed native PCM multi-track mixer with smooth voice-activity BGM ducking & tanh soft-clipping.
#[no_mangle]
pub extern "system" fn Java_com_sarim_smotion_nativecore_SmotionRustCore_nativeMixAndSoftClipPcm<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    voice_arr: JFloatArray<'local>,
    bgm_arr: JFloatArray<'local>,
    voice_gain: jfloat,
    bgm_gain: jfloat,
    duck_amount: jfloat,
) -> JShortArray<'local> {
    let v_len = env.get_array_length(&voice_arr).unwrap_or(0).max(0) as usize;
    let b_len = env.get_array_length(&bgm_arr).unwrap_or(0).max(0) as usize;
    let mut voice = vec![0.0f32; v_len];
    let mut bgm = vec![0.0f32; b_len];
    if v_len > 0 && env.get_float_array_region(&voice_arr, 0, &mut voice).is_err() {
        return JObject::null().into();
    }
    if b_len > 0 && env.get_float_array_region(&bgm_arr, 0, &mut bgm).is_err() {
        return JObject::null().into();
    }

    let n = v_len.max(b_len);
    let mut out = vec![0i16; n];
    let duck = duck_amount.clamp(0.0, 0.92);
    let mut env_level = 0.0f32;

    for i in 0..n {
        let v = if i < v_len { voice[i] } else { 0.0 };
        let b = if i < b_len { bgm[i] } else { 0.0 };
        let abs_v = v.abs();
        let coeff = if abs_v > env_level { 0.02f32 } else { 0.0008f32 };
        env_level += coeff * (abs_v - env_level);
        let duck_factor = if env_level > 0.025 { 1.0 - duck } else { 1.0 };
        let mixed = v * voice_gain + b * bgm_gain * duck_factor;
        let clipped = mixed.tanh().clamp(-1.0, 1.0);
        out[i] = (clipped * 32767.0) as i16;
    }

    match env.new_short_array(out.len() as i32) {
        Ok(arr) => {
            if env.set_short_array_region(&arr, 0, &out).is_ok() {
                arr
            } else {
                JObject::null().into()
            }
        }
        Err(_) => JObject::null().into(),
    }
}
