package com.siddu.remote.utils

/** Upper-case, zero-padded hexadecimal, independent of the device locale. */
fun Int.toHex(digits: Int): String = Integer.toHexString(this).uppercase().padStart(digits, '0')
