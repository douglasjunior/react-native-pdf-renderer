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
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.Lock;

/**
 * Reads page content and searches the document off the main thread.
 * <p>
 * A renderer allows one open page at a time and pages are rendered on the main thread, so
 * every path opens pages while holding the same fair lock, one page per acquisition: the main
 * thread waits at most for the page being read.
 * <p>
 * Links are always read, because taps need them. Text and image descriptions are read only
 * while an accessibility service is on, see {@link #setReadText}.
 */
public final class PdfContentManager {
    private static final String TAG = "PdfContentManager";
    private static final int CACHE_PAGES = 64;
    /** Pages farther than this from the visible range are skipped when their turn comes. */
    private static final int PREFETCH_MARGIN = 2;

    /** One thread for every viewer: the PDF engine serializes natively anyway. */
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "PdfContentReader");
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });

    public interface Listener {
        void onPageContentReady();
    }

    public interface SearchCallback {
        /** {@code result} is null when the device cannot search. */
        void onSearchDone(@Nullable PdfSearchResult result);
    }

    private final Lock mLock;
    private final Listener mListener;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final LruCache<Integer, PdfPageContent> mCache = new LruCache<>(CACHE_PAGES);
    private final Set<Integer> mPending = new HashSet<>();
    private volatile int mGeneration;
    private volatile int mSearchGeneration;
    private volatile int mFirstVisible;
    private volatile int mLastVisible = Integer.MAX_VALUE;
    private boolean mReadText;
    // Guarded by mLock.
    @Nullable
    private PdfSession mSession;

    public PdfContentManager(Lock sessionLock, Listener listener) {
        mLock = sessionLock;
        mListener = listener;
    }

    public static boolean isEnabled() {
        return PdfSupport.isContentAvailable();
    }

    /** Must be called whenever the document changes or closes. */
    @MainThread
    public void setSession(@Nullable PdfSession session) {
        mLock.lock();
        try {
            mSession = session;
            mGeneration++;
        } finally {
            mLock.unlock();
        }
        mFirstVisible = 0;
        mLastVisible = Integer.MAX_VALUE;
        mCache.evictAll();
        mPending.clear();
    }

    /** Reads text and image descriptions too, for accessibility services. Pages already read are upgraded on request. */
    @MainThread
    public void setReadText(boolean readText) {
        mReadText = readText;
    }

    /** Ignored while the list has no laid-out items (both positions are -1 right after a source change). */
    @MainThread
    public void setVisibleRange(int first, int last) {
        if (first < 0 || last < 0) return;
        mFirstVisible = first;
        mLastVisible = last;
    }

    @Nullable
    @MainThread
    public PdfPageContent get(int pageIndex) {
        return mCache.get(pageIndex);
    }

    @MainThread
    public void request(final int pageIndex) {
        if (!isEnabled() || pageIndex < 0 || mPending.contains(pageIndex)) return;

        PdfPageContent cached = mCache.get(pageIndex);
        if (cached != null && (cached.includesText || !mReadText)) return;

        mPending.add(pageIndex);
        final int generation = mGeneration;
        final boolean includeText = mReadText;
        EXECUTOR.execute(() -> {
            final PdfPageContent content = isNearVisibleRange(pageIndex) ? read(generation, pageIndex, includeText) : null;
            mMainHandler.post(() -> {
                if (generation != mGeneration) return;
                mPending.remove(pageIndex);
                if (content == null) return;
                mCache.put(pageIndex, content);
                mListener.onPageContentReady();
            });
        });
    }

    private boolean isNearVisibleRange(int pageIndex) {
        return pageIndex >= (long) mFirstVisible - PREFETCH_MARGIN && pageIndex <= (long) mLastVisible + PREFETCH_MARGIN;
    }

    @Nullable
    private PdfPageContent read(int generation, int pageIndex, boolean includeText) {
        mLock.lock();
        try {
            if (generation != mGeneration || mSession == null || pageIndex >= mSession.getPageCount()) return null;

            try (PdfPage page = mSession.openPage(pageIndex)) {
                return page.readContent(includeText);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Error reading the content of page " + pageIndex, e);
            return null;
        } finally {
            mLock.unlock();
        }
    }

    /**
     * Searches the pages in order, one page per task, so content requests and rendering keep
     * going during a long search, and stops after {@code maxResults} matches (0 for no limit).
     * Without a document it finds nothing. The callback runs on the main thread, and not at all
     * if the search was cancelled or the document changed meanwhile.
     */
    @MainThread
    public void search(String query, int maxResults, SearchCallback callback) {
        int searchGeneration = ++mSearchGeneration;
        EXECUTOR.execute(new SearchTask(query, maxResults, mGeneration, searchGeneration, callback));
    }

    @MainThread
    public void cancelSearch() {
        mSearchGeneration++;
    }

    private final class SearchTask implements Runnable {
        private final String mQuery;
        private final int mMaxResults;
        private final int mDocumentGeneration;
        private final int mSearchGeneration;
        private final SearchCallback mCallback;
        private final PdfSearchResult.Builder mResult = new PdfSearchResult.Builder();
        private int mPageIndex;

        SearchTask(String query, int maxResults, int documentGeneration, int searchGeneration, SearchCallback callback) {
            mQuery = query;
            mMaxResults = maxResults;
            mDocumentGeneration = documentGeneration;
            mSearchGeneration = searchGeneration;
            mCallback = callback;
        }

        @Override
        public void run() {
            if (isCancelled()) return;

            boolean supported;
            boolean hasNextPage;
            mLock.lock();
            try {
                if (mDocumentGeneration != mGeneration) return;

                int pageCount = mSession == null ? 0 : mSession.getPageCount();
                supported = mPageIndex >= pageCount || searchPage(mPageIndex);
                mPageIndex++;
                hasNextPage = supported && mPageIndex < pageCount && !isFull();
            } finally {
                mLock.unlock();
            }

            if (hasNextPage) {
                EXECUTOR.execute(this);
            } else {
                finish(supported ? mResult.build() : null);
            }
        }

        /** Called with {@code mLock} held. Returns false when the device cannot search. */
        private boolean searchPage(int pageIndex) {
            try (PdfPage page = mSession.openPage(pageIndex)) {
                List<List<RectF>> pageMatches = page.search(mQuery);
                if (pageMatches == null) return false;

                for (List<RectF> rects : pageMatches) {
                    if (isFull()) break;
                    mResult.add(new PdfSearchMatch(pageIndex, page.getWidth(), rects));
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "Error searching page " + pageIndex, e);
            }
            return true;
        }

        private boolean isFull() {
            return mMaxResults > 0 && mResult.size() >= mMaxResults;
        }

        private boolean isCancelled() {
            return mDocumentGeneration != mGeneration || mSearchGeneration != PdfContentManager.this.mSearchGeneration;
        }

        private void finish(@Nullable PdfSearchResult result) {
            mMainHandler.post(() -> {
                if (!isCancelled()) {
                    mCallback.onSearchDone(result);
                }
            });
        }
    }
}
