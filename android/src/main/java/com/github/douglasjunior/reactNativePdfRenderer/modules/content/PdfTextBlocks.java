// MIT License

// Copyright (c) 2023 Douglas Nassif Roma Junior

// Permission is hereby granted, free of charge, to any person obtaining a copy
// of this software and associated documentation files (the "Software"), to deal
// in the Software without restriction, including without limitation the rights
// to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
// copies of the Software, and to permit persons to whom the Software is
// furnished to do so, subject to the following conditions:

// The above copyright notice and this permission notice shall be included in all
// copies or substantial portions of the Software.

// THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
// IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
// FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
// AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
// LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
// OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
// SOFTWARE.

package com.github.douglasjunior.reactNativePdfRenderer.modules.content;

import android.graphics.RectF;
import android.graphics.pdf.content.PdfPageTextContent;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresExtension;

import java.util.ArrayList;
import java.util.List;

/**
 * Groups the text of a page into paragraph-like blocks, so a screen reader reads a
 * paragraph at a time instead of a line at a time.
 */
@RequiresExtension(extension = Build.VERSION_CODES.S, version = PdfSupport.S_EXT_PDF_CONTENT)
final class PdfTextBlocks {
    private static final float MAX_LINE_HEIGHT_RATIO = 1.3f;
    private static final float MAX_LINE_OVERLAP = 0.5f;
    private static final float MAX_LINE_GAP = 0.8f;

    private final List<PdfPageContent.TextBlock> mLines = new ArrayList<>();

    void addAll(List<PdfPageTextContent> texts) {
        for (PdfPageTextContent text : texts) {
            addLines(text.getText(), text.getBounds());
        }
    }

    List<PdfPageContent.TextBlock> build() {
        List<PdfPageContent.TextBlock> blocks = new ArrayList<>();
        StringBuilder text = null;
        RectF bounds = null;
        PdfPageContent.TextBlock previous = null;

        for (PdfPageContent.TextBlock line : mLines) {
            if (previous != null && isSameBlock(previous.bounds, line.bounds)) {
                appendLine(text, line.text);
                bounds.union(line.bounds);
            } else {
                if (text != null) {
                    blocks.add(new PdfPageContent.TextBlock(text.toString(), bounds));
                }
                text = new StringBuilder(line.text);
                bounds = new RectF(line.bounds);
            }
            previous = line;
        }

        if (text != null) {
            blocks.add(new PdfPageContent.TextBlock(text.toString(), bounds));
        }
        return blocks;
    }

    /** One line per rectangle when the counts match; otherwise the whole run as one line. */
    private void addLines(@Nullable String text, @Nullable List<RectF> rects) {
        if (text == null || rects == null || rects.isEmpty()) return;

        List<String> lines = new ArrayList<>();
        for (String line : text.split("\r\n|\r|\n")) {
            if (!line.trim().isEmpty()) {
                lines.add(line.trim());
            }
        }

        if (lines.size() == rects.size()) {
            for (int i = 0; i < lines.size(); i++) {
                mLines.add(new PdfPageContent.TextBlock(lines.get(i), new RectF(rects.get(i))));
            }
            return;
        }

        String joined = text.replaceAll("\\s+", " ").trim();
        if (!joined.isEmpty()) {
            mLines.add(new PdfPageContent.TextBlock(joined, union(rects)));
        }
    }

    private static void appendLine(StringBuilder text, String line) {
        boolean hyphenated = text.length() > 0 && text.charAt(text.length() - 1) == '-';
        if (hyphenated) {
            text.setLength(text.length() - 1);
        } else {
            text.append(' ');
        }
        text.append(line);
    }

    /** The next line starts right below the previous one, overlaps it and has a similar font size. */
    private static boolean isSameBlock(RectF previous, RectF next) {
        float previousHeight = previous.height();
        float nextHeight = next.height();
        if (previousHeight <= 0 || nextHeight <= 0) return false;

        float heightRatio = Math.max(previousHeight, nextHeight) / Math.min(previousHeight, nextHeight);
        if (heightRatio > MAX_LINE_HEIGHT_RATIO) return false;

        float gap = next.top - previous.bottom;
        if (gap < -MAX_LINE_OVERLAP * nextHeight || gap > MAX_LINE_GAP * nextHeight) return false;

        return Math.min(previous.right, next.right) > Math.max(previous.left, next.left);
    }

    private static RectF union(List<RectF> rects) {
        RectF union = new RectF(rects.get(0));
        for (int i = 1; i < rects.size(); i++) {
            union.union(rects.get(i));
        }
        return union;
    }
}
