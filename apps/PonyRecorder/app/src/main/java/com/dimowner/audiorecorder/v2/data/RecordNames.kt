/*
 * Copyright 2024 Dmytro Ponomarenko
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// PonyDroidOS: moved here from v2/app/AppExtensions.kt when the Compose UI was removed (December 2026).

package com.dimowner.audiorecorder.v2.data

import com.dimowner.audiorecorder.util.FileUtil
import com.dimowner.audiorecorder.v2.data.model.NameFormat
import com.dimowner.audiorecorder.v2.data.model.formatRecordName
import com.dimowner.audiorecorder.v2.data.model.presetTokens

/**
 * Generates a new record name based on the specified [NameFormat].
 * This extension function creates a unique name for an audio recording according to
 * the format type. The record counter is always incremented regardless of the format used.
 *
 * The name format depends on the [NameFormat] type:
 * - [NameFormat.Record]: Numbered format (e.g., "Record-1")
 * - [NameFormat.Date]: Date-based format
 * - [NameFormat.DateUs]: US date format
 * - [NameFormat.DateIso8601]: ISO 8601 date format
 * - [NameFormat.DateLong]: Date with the month spelled out, localised
 * - [NameFormat.Timestamp]: Unix timestamp format
 * - [NameFormat.Custom]: The format built by the user in the name format constructor
 * @param prefs The preferences instance used to access and increment the record counter.
 * @return A formatted string to be used as the record name.
 */
fun NameFormat.getNewRecordName(prefs: PrefsV2): String {
    val recordName = when (this) {
        NameFormat.Record -> {
            FileUtil.generateRecordNameCounted(prefs.recordCounter)
        }
        NameFormat.Date -> FileUtil.generateRecordNameDateVariant()
        NameFormat.DateUs -> FileUtil.generateRecordNameDateUS()
        NameFormat.DateIso8601 -> FileUtil.generateRecordNameDateISO8601()
        //Month names come from the locale, so the rendered name has to be sanitised.
        NameFormat.DateLong -> FileUtil.removeUnallowedSignsFromName(
            NameFormat.DateLong.presetTokens().orEmpty().formatRecordName()
        )
        NameFormat.Timestamp -> FileUtil.generateRecordNameMills()
        NameFormat.Custom -> {
            val customName = FileUtil.removeUnallowedSignsFromName(
                prefs.customNameFormat.formatRecordName(counter = prefs.recordCounter)
            )
            //An empty custom format would produce an unusable file name, fall back to the default.
            customName.ifBlank { FileUtil.generateRecordNameCounted(prefs.recordCounter) }
        }
    }
    prefs.incrementRecordCounter()

    return recordName
}
