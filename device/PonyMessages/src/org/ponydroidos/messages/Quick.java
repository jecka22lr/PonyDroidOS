// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import android.app.IntentService;
import android.content.Intent;
import android.net.Uri;

/** "Can't talk now": the answer to a call that comes from the call screen. */
public class Quick extends IntentService {
    /** Answers from the call screen ("can't talk now"). */
    public Quick() { super("quick"); }
    /** Sends the text without showing anything. */
    @Override protected void onHandleIntent(Intent i) {
        if (i == null || i.getData() == null) return; String t = i.getStringExtra(Intent.EXTRA_TEXT); java.util.List<String> to = To.numbers(i.getData()); if (t == null || t.isEmpty() || to.isEmpty()) return;
        Post.text(this, Store.thread(this, to), to, t);
    }
}
