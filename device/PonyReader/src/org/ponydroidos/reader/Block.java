// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.reader;

/** One paragraph, picture or table row of a document. */
final class Block {
    CharSequence text = "";
    /** 1 to 6 = heading. */
    int head, indent;
    String bullet;
    /** The picture's name inside the document. */
    String image;
    /** A table row. In a sheet the columns have fixed places, in a text they share the width. */
    CharSequence[] cells;
    boolean sheet, code, quote, line;
    /** An empty piece, filled in by whoever makes it. */
    Block() { }
    /** A paragraph. */
    Block(CharSequence t) { text = t; }
    /** A heading, 1 is the biggest. */
    static Block head(CharSequence t, int n) { Block b = new Block(t); b.head = n; return b; }
    /** Whether there is nothing in it to show. */
    boolean empty() { return image == null && cells == null && !line && text.toString().trim().isEmpty(); }
}
