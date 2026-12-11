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

package com.github.douglasjunior.reactNativePdfRenderer.modules.search;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import androidx.annotation.Nullable;

import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchMatch;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchResult;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfVisiblePage;

import java.util.List;

/**
 * The matches of the last search, drawn over the visible pages they belong to. Without
 * {@code visible}, only the focused match is drawn.
 */
final class PdfSearchHighlights {
    private final Paint mMatchPaint = new Paint();
    private final Paint mFocusedMatchPaint = new Paint();
    private final RectF mRect = new RectF();
    @Nullable
    private PdfSearchResult mResult;
    private boolean mVisible;
    @Nullable
    private PdfSearchMatch mFocused;

    PdfSearchHighlights() {
        mMatchPaint.setColor(Color.argb(90, 255, 214, 0));
        mFocusedMatchPaint.setColor(Color.argb(130, 255, 120, 0));
    }

    void show(PdfSearchResult result, boolean visible) {
        mResult = result;
        mVisible = visible;
        mFocused = null;
    }

    void clear() {
        mResult = null;
        mFocused = null;
    }

    /** Marks the match at {@code index} and returns it, or null when out of range. */
    @Nullable
    PdfSearchMatch focus(int index) {
        if (mResult == null || index < 0 || index >= mResult.matches.size()) return null;

        mFocused = mResult.matches.get(index);
        return mFocused;
    }

    boolean hasHighlights() {
        return mFocused != null || (mVisible && mResult != null && !mResult.matches.isEmpty());
    }

    void draw(Canvas canvas, List<PdfVisiblePage> visiblePages) {
        if (!hasHighlights()) return;

        for (PdfVisiblePage page : visiblePages) {
            if (mVisible) {
                for (PdfSearchMatch match : mResult.matchesOnPage(page.pageIndex)) {
                    drawMatch(canvas, page, match, match == mFocused ? mFocusedMatchPaint : mMatchPaint);
                }
            } else if (mFocused != null && mFocused.pageIndex == page.pageIndex) {
                drawMatch(canvas, page, mFocused, mFocusedMatchPaint);
            }
        }
    }

    private void drawMatch(Canvas canvas, PdfVisiblePage page, PdfSearchMatch match, Paint paint) {
        for (RectF bounds : match.rects) {
            mRect.set(bounds);
            page.pageToHost.mapRect(mRect);
            canvas.drawRect(mRect, paint);
        }
    }
}
