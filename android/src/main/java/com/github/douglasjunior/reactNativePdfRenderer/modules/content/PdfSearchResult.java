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

import android.util.SparseArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every match of a search in reading order, also grouped by page for drawing. */
public final class PdfSearchResult {
    public final List<PdfSearchMatch> matches;
    private final SparseArray<List<PdfSearchMatch>> mMatchesByPage;

    private PdfSearchResult(List<PdfSearchMatch> matches, SparseArray<List<PdfSearchMatch>> matchesByPage) {
        this.matches = Collections.unmodifiableList(matches);
        mMatchesByPage = matchesByPage;
    }

    public List<PdfSearchMatch> matchesOnPage(int pageIndex) {
        List<PdfSearchMatch> matches = mMatchesByPage.get(pageIndex);
        return matches == null ? Collections.emptyList() : matches;
    }

    static final class Builder {
        private final List<PdfSearchMatch> mMatches = new ArrayList<>();
        private final SparseArray<List<PdfSearchMatch>> mMatchesByPage = new SparseArray<>();

        void add(PdfSearchMatch match) {
            mMatches.add(match);
            List<PdfSearchMatch> pageMatches = mMatchesByPage.get(match.pageIndex);
            if (pageMatches == null) {
                pageMatches = new ArrayList<>();
                mMatchesByPage.put(match.pageIndex, pageMatches);
            }
            pageMatches.add(match);
        }

        int size() {
            return mMatches.size();
        }

        PdfSearchResult build() {
            return new PdfSearchResult(mMatches, mMatchesByPage);
        }
    }
}
