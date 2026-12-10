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

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** The matches of the last search, drawn over the visible pages they belong to. */
public final class PdfSearchHighlights {
    private final Paint mMatchPaint = new Paint();
    private final Paint mFocusedMatchPaint = new Paint();
    private final RectF mRect = new RectF();
    private List<PdfSearchMatch> mMatches = Collections.emptyList();
    private boolean mVisible;
    private int mFocusedIndex = -1;

    public PdfSearchHighlights() {
        mMatchPaint.setColor(Color.argb(90, 255, 214, 0));
        mFocusedMatchPaint.setColor(Color.argb(130, 255, 120, 0));
    }

    public void set(List<PdfSearchMatch> matches, boolean visible) {
        mMatches = matches;
        mVisible = visible;
        mFocusedIndex = -1;
    }

    public void clear() {
        set(Collections.emptyList(), false);
    }

    /** Marks the match at {@code index} and returns it, or null when out of range. */
    @Nullable
    public PdfSearchMatch focus(int index) {
        if (index < 0 || index >= mMatches.size()) return null;

        mFocusedIndex = index;
        return mMatches.get(index);
    }

    public boolean isVisible() {
        return mVisible && !mMatches.isEmpty();
    }

    public void draw(Canvas canvas, List<PdfVisiblePage> visiblePages) {
        if (!isVisible()) return;

        for (var page : visiblePages) {
            for (var i = 0; i < mMatches.size(); i++) {
                var match = mMatches.get(i);
                if (match.pageIndex != page.pageIndex) continue;

                var paint = i == mFocusedIndex ? mFocusedMatchPaint : mMatchPaint;
                drawMatch(canvas, page, match, paint);
            }
        }
    }

    private void drawMatch(Canvas canvas, PdfVisiblePage page, PdfSearchMatch match, Paint paint) {
        for (var bounds : match.rects) {
            mRect.set(bounds);
            page.pageToHost.mapRect(mRect);
            canvas.drawRect(mRect, paint);
        }
    }
}
