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

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;

import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfContentManager;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchMatch;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchResult;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfVisiblePage;

import java.util.List;

/**
 * Runs the searches of one view. Every request ends with exactly one {@link Host#onSearchDone}:
 * found, unsupported or cancelled (by a new search, {@link #clear}, or a document change).
 * <p>
 * A request names the document it was made for. React Native can deliver the command before
 * the props that open that document, so a request for a document that is not open yet waits
 * for it instead of running on the current one.
 */
@MainThread
public final class PdfSearchController {

    public interface Host {
        /** The document most recently asked for, open or still loading. */
        String getSource();

        boolean isLoadingSource();

        boolean isDocumentOpen();

        void onSearchDone(int requestId, PdfSearchStatus status, @Nullable PdfSearchResult result);

        void onHighlightsChanged();
    }

    private static final class Request {
        final int id;
        final String query;
        final boolean highlight;
        final int maxResults;
        final String source;

        Request(int id, String query, boolean highlight, int maxResults, String source) {
            this.id = id;
            this.query = query;
            this.highlight = highlight;
            this.maxResults = maxResults;
            this.source = source;
        }
    }

    private final Host mHost;
    private final PdfContentManager mContent;
    private final PdfSearchHighlights mHighlights = new PdfSearchHighlights();
    @Nullable
    private Request mWaiting;
    @Nullable
    private Request mRunning;

    public PdfSearchController(Host host, PdfContentManager content) {
        mHost = host;
        mContent = content;
    }

    /** @param maxResults stops after this many matches; 0 for no limit */
    public void search(int requestId, String query, boolean highlight, int maxResults, String source) {
        clear();
        Request request = new Request(requestId, query, highlight, maxResults, source);
        if (!PdfContentManager.isEnabled()) {
            mHost.onSearchDone(request.id, PdfSearchStatus.UNSUPPORTED, null);
        } else if (!source.equals(mHost.getSource()) || mHost.isLoadingSource()) {
            mWaiting = request;
        } else {
            start(request);
        }
    }

    /** Called before a document starts loading: only a request made for it keeps waiting. */
    public void onSourceChanging(String source) {
        cancelRunning();
        if (mWaiting != null && !mWaiting.source.equals(source)) {
            cancelWaiting();
        }
        clearHighlights();
    }

    /** The document asked for is open, or closed when the source is empty. */
    public void onSourceReady() {
        Request request = mWaiting;
        mWaiting = null;
        if (request != null) {
            start(request);
        }
    }

    public void onSourceFailed() {
        cancelWaiting();
    }

    /** Cancels the pending requests and removes the highlights. */
    public void clear() {
        cancelWaiting();
        cancelRunning();
        clearHighlights();
    }

    /** The view is gone: stops the work without reporting it. */
    public void close() {
        mWaiting = null;
        mRunning = null;
        mContent.cancelSearch();
        mHighlights.clear();
    }

    /** Marks a match of the last search and returns it, or null when out of range. */
    @Nullable
    public PdfSearchMatch focus(int index) {
        PdfSearchMatch match = mHighlights.focus(index);
        if (match != null) {
            mHost.onHighlightsChanged();
        }
        return match;
    }

    public boolean hasHighlights() {
        return mHighlights.hasHighlights();
    }

    public void draw(Canvas canvas, List<PdfVisiblePage> visiblePages) {
        mHighlights.draw(canvas, visiblePages);
    }

    private void start(Request request) {
        if (!mHost.isDocumentOpen()) {
            // Nothing open: the document failed to load or the source is empty.
            mHost.onSearchDone(request.id, PdfSearchStatus.CANCELLED, null);
            return;
        }

        mRunning = request;
        mContent.search(request.query, request.maxResults, result -> {
            if (mRunning != request) return;

            mRunning = null;
            mHighlights.show(result, request.highlight);
            mHost.onHighlightsChanged();
            mHost.onSearchDone(request.id, PdfSearchStatus.FOUND, result);
        });
    }

    private void cancelWaiting() {
        Request request = mWaiting;
        mWaiting = null;
        if (request != null) {
            mHost.onSearchDone(request.id, PdfSearchStatus.CANCELLED, null);
        }
    }

    private void cancelRunning() {
        Request request = mRunning;
        mRunning = null;
        if (request != null) {
            mContent.cancelSearch();
            mHost.onSearchDone(request.id, PdfSearchStatus.CANCELLED, null);
        }
    }

    private void clearHighlights() {
        boolean hadHighlights = mHighlights.hasHighlights();
        mHighlights.clear();
        if (hadHighlights) {
            mHost.onHighlightsChanged();
        }
    }
}
