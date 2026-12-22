/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

package com.dimowner.audiorecorder.pony

import android.content.Context
import com.dimowner.audiorecorder.audio.player.PlayerContractNew
import com.dimowner.audiorecorder.v2.data.FileDataSource
import com.dimowner.audiorecorder.v2.data.PrefsV2
import com.dimowner.audiorecorder.v2.data.RecordsDataSource
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** The upstream singletons the keypad screens use, without making them Hilt activities. */
@EntryPoint
@InstallIn(SingletonComponent::class)
/** The parts of the original recorder that our screens use. */
interface PonyDeps {
    fun prefs(): PrefsV2
    fun records(): RecordsDataSource
    fun files(): FileDataSource
    fun player(): PlayerContractNew.Player

    companion object {
        fun get(context: Context): PonyDeps =
            EntryPointAccessors.fromApplication(context.applicationContext, PonyDeps::class.java)
    }
}
