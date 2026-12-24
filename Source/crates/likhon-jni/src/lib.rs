// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
//! The typing engine for the Android keyboard: `likhon_ffi::Session` for Kotlin (Android/app, `Engine.kt`).
//!
//! No typing logic lives here. Text crosses as UTF-16 (Java's own form), never as "modified UTF-8". One session is
//! used by one thread at a time (Kotlin's side keeps to that): it may be made and loaded on a worker thread and then
//! handed to the main thread. Nothing is logged.

use jni_sys::{jboolean, jclass, jint, jlong, jobjectArray, jsize, jstring, JNIEnv};
use likhon_ffi::{Session, Step};
use likhon_store::UserData;
use std::path::Path;

/// What `step` can do; the numbers are Engine.kt's.
pub const KEY: i32 = 0;
pub const BACKSPACE: i32 = 1;
pub const PICK: i32 = 2;
pub const ACCEPT: i32 = 3;
pub const RESET: i32 = 4;
pub const CANCEL: i32 = 5;

/// Runs one step and returns it as text for Kotlin: used ("1" or "0"), commit, preedit, the selected row, then the
/// suggestion rows. An unknown step or a character that is not one does nothing.
pub fn step(s: &mut Session, op: i32, arg: i32) -> Vec<String> {
    let done = match op {
        KEY => u32::try_from(arg).ok().and_then(char::from_u32).map(|ch| s.key(ch)),
        BACKSPACE => Some(s.backspace()),
        PICK => usize::try_from(arg).ok().map(|i| s.pick(i)),
        ACCEPT => Some(s.accept()),
        RESET => Some(s.reset()),
        CANCEL => Some(s.cancel()),
        _ => None,
    };
    let Step { consumed, commit, preedit } = done.unwrap_or_default();
    let mut out = vec![if consumed { "1" } else { "0" }.to_string(), commit, preedit, s.selected().to_string()];
    out.extend(s.candidates().into_iter().map(String::from));
    out
}

// ---- JNI ---------------------------------------------------------------------------------------------------------

/// # Safety
/// `env` is the caller's JNI environment and `s` a string reference or null.
unsafe fn text(env: *mut JNIEnv, s: jstring) -> String {
    if s.is_null() {
        return String::new();
    }
    let jni = &(**env).v1_6;
    let n = (jni.GetStringLength)(env, s);
    let mut units = vec![0u16; n.max(0) as usize];
    (jni.GetStringRegion)(env, s, 0, n, units.as_mut_ptr());
    String::from_utf16_lossy(&units)
}

/// # Safety
/// `env` is the caller's JNI environment.
unsafe fn java(env: *mut JNIEnv, s: &str) -> jstring {
    let units: Vec<u16> = s.encode_utf16().collect();
    ((**env).v1_6.NewString)(env, units.as_ptr(), units.len() as jsize)
}

/// A `String[]`, or null when Java is out of memory (an exception is then pending).
///
/// # Safety
/// `env` is the caller's JNI environment.
unsafe fn java_array(env: *mut JNIEnv, items: &[String]) -> jobjectArray {
    let jni = &(**env).v1_6;
    let class = (jni.FindClass)(env, c"java/lang/String".as_ptr());
    if class.is_null() {
        return std::ptr::null_mut();
    }
    let array = (jni.NewObjectArray)(env, items.len() as jsize, class, std::ptr::null_mut());
    if array.is_null() {
        return array;
    }
    for (i, item) in items.iter().enumerate() {
        let s = java(env, item);
        if s.is_null() {
            return std::ptr::null_mut();
        }
        (jni.SetObjectArrayElement)(env, array, i as jsize, s);
        (jni.DeleteLocalRef)(env, s);
    }
    array
}

/// # Safety
/// `handle` is 0 or a live handle from `nativeNew`, used by one thread at a time.
unsafe fn session<'a>(handle: jlong) -> Option<&'a mut Session> {
    (handle as *mut Session).as_mut()
}

#[no_mangle]
pub extern "system" fn Java_app_likhon_keyboard_Engine_nativeNew(_env: *mut JNIEnv, _class: jclass) -> jlong {
    Box::into_raw(Box::new(Session::new())) as jlong
}

/// # Safety
/// `handle` is from `nativeNew` and not used again.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeFree(_env: *mut JNIEnv, _class: jclass, handle: jlong) {
    if handle != 0 {
        drop(Box::from_raw(handle as *mut Session));
    }
}

/// # Safety
/// Called by the JVM; see `session`.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeLoadDictionary(env: *mut JNIEnv, _class: jclass, handle: jlong, path: jstring) -> jboolean {
    let path = text(env, path);
    session(handle).is_some_and(|s| s.load_dictionary(Path::new(&path)).is_ok())
}

/// # Safety
/// Called by the JVM; see `session`.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeOpenUserData(env: *mut JNIEnv, _class: jclass, handle: jlong, path: jstring) -> jboolean {
    let path = text(env, path);
    session(handle).is_some_and(|s| s.open_user_data(Path::new(&path)).is_ok())
}

/// # Safety
/// Called by the JVM; see `session`.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeApplySettings(env: *mut JNIEnv, _class: jclass, handle: jlong, json: jstring) -> jboolean {
    let json = text(env, json);
    session(handle).is_some_and(|s| s.apply_settings(&json))
}

/// # Safety
/// Called by the JVM; see `session`.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeSetPrivate(_env: *mut JNIEnv, _class: jclass, handle: jlong, private: jboolean) {
    if let Some(s) = session(handle) {
        s.set_private(private);
    }
}

/// # Safety
/// Called by the JVM; see `session`.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeStep(env: *mut JNIEnv, _class: jclass, handle: jlong, op: jint, arg: jint) -> jobjectArray {
    match session(handle) {
        Some(s) => java_array(env, &step(s, op, arg)),
        None => std::ptr::null_mut(),
    }
}

/// The words Likhon learned (most used first), for the settings screen. Empty when there is no file yet.
///
/// # Safety
/// Called by the JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeLearned(env: *mut JNIEnv, _class: jclass, path: jstring) -> jobjectArray {
    let path = text(env, path);
    java_array(env, &learned(Path::new(&path)))
}

/// Deletes every learned word. True when none is left.
///
/// # Safety
/// Called by the JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_app_likhon_keyboard_Engine_nativeForget(env: *mut JNIEnv, _class: jclass, path: jstring) -> jboolean {
    let path = text(env, path);
    forget(Path::new(&path))
}

fn learned(path: &Path) -> Vec<String> {
    if !path.exists() {
        return Vec::new();
    }
    UserData::open(path).map(|u| u.learned()).unwrap_or_default()
}

fn forget(path: &Path) -> bool {
    if !path.exists() {
        return true;
    }
    UserData::open(path).is_ok_and(|u| {
        u.forget_learned();
        u.learned_count() == 0
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn full_dictionary() -> Session {
        let mut s = Session::new();
        // The dictionary the APK carries.
        s.load_dictionary(&Path::new(env!("CARGO_MANIFEST_DIR")).join("../../assets/dict/mpl/words.full.sqlite")).expect("dictionary");
        s
    }

    fn type_in(s: &mut Session, keys: &str) -> String {
        let (mut doc, mut pre) = (String::new(), String::new());
        for ch in keys.chars() {
            let r = step(s, KEY, ch as i32);
            doc.push_str(&r[1]);
            pre = r[2].clone();
        }
        doc + &pre
    }

    #[test]
    fn a_step_carries_the_word_then_the_commit() {
        let mut s = Session::new();
        step(&mut s, KEY, 'a' as i32);
        step(&mut s, KEY, 'm' as i32);
        assert_eq!(step(&mut s, KEY, 'i' as i32), ["1", "", "আমি", "0"]);
        assert_eq!(step(&mut s, KEY, ' ' as i32), ["1", "আমি ", "", "0"]);
        assert_eq!(step(&mut s, BACKSPACE, 0), ["0", "", "", "0"]);
    }

    #[test]
    fn the_shipped_dictionary_keeps_common_words_as_typed() {
        for (keys, want) in [("ami ", "আমি "), ("bangladesh ", "বাংলাদেশ "), ("amar sOnar bangla ", "আমার সোনার বাংলা ")] {
            assert_eq!(type_in(&mut full_dictionary(), keys), want, "{keys}");
        }
    }

    #[test]
    fn rows_follow_the_selected_one_and_a_pick_types_one_once() {
        let mut s = full_dictionary();
        type_in(&mut s, "bang");
        let r = step(&mut s, KEY, 'l' as i32);
        assert!(r.len() > 5, "{r:?}");
        let selected: usize = r[3].parse().unwrap();
        assert!(selected < r.len() - 4);
        assert_eq!(step(&mut s, PICK, 1)[1], format!("{} ", r[5]));
        assert_eq!(step(&mut s, PICK, 1), ["0", "", "", "0"]);
    }

    #[test]
    fn bad_steps_do_nothing() {
        let mut s = Session::new();
        type_in(&mut s, "am");
        for (op, arg) in [(KEY, -1), (KEY, 0xD800), (PICK, -1), (PICK, 99), (42, 0)] {
            assert_eq!(step(&mut s, op, arg)[..2], ["0", ""], "{op} {arg}");
        }
        assert_eq!(step(&mut s, RESET, 0)[1], "আম");
    }

    #[test]
    fn learned_words_can_be_listed_and_forgotten_while_the_keyboard_has_the_file_open() {
        let dir = std::env::temp_dir().join(format!("likhon-jni-test-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let db = dir.join("user.sqlite");
        assert!(learned(&db).is_empty() && !db.exists());
        let mut s = Session::new();
        s.open_user_data(&db).unwrap();
        type_in(&mut s, "ami tumi ami ");
        assert_eq!(learned(&db), ["আমি", "তুমি"]);
        assert!(forget(&db));
        assert!(learned(&db).is_empty());
        type_in(&mut s, "ami ");
        assert_eq!(learned(&db), ["আমি"]);
        std::fs::remove_dir_all(&dir).ok();
    }
}
