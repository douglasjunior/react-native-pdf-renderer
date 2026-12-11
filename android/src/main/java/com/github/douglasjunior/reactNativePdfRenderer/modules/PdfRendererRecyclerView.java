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

package com.github.douglasjunior.reactNativePdfRenderer.modules;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.douglasjunior.reactNativePdfRenderer.BuildConfig;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfAccessibilityHelper;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfContentManager;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfHostAccessibilityDelegate;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfPageContent;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchResult;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSession;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfVisiblePage;
import com.github.douglasjunior.reactNativePdfRenderer.modules.search.PdfSearchController;
import com.github.douglasjunior.reactNativePdfRenderer.modules.search.PdfSearchStatus;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

@SuppressLint({"ViewConstructor", "NotifyDataSetChanged"})
public class PdfRendererRecyclerView extends RecyclerView implements PdfAccessibilityHelper.Host {
    public static final String ERROR_REASON_PASSWORD = "password";
    public static final String ERROR_REASON_INVALID = "invalid";
    private static final String TAG = "PdfRendererRecyclerView";

    /**
     * Held whenever a page is open: rendering (main thread), content reading and search
     * (background) share one renderer, which allows a single open page. Rendering never waits
     * for it: when a background read holds it, the page is rendered on the next frame.
     */
    private final ReentrantLock mSessionLock = new ReentrantLock();
    private final PdfContentManager mContentManager;
    private final PdfSearchController mSearch;
    @Nullable
    private final PdfAccessibilityHelper mAccessibilityHelper;
    private final AccessibilityManager.AccessibilityStateChangeListener mAccessibilityStateListener =
            this::onAccessibilityStateChanged;
    private final List<PdfVisiblePage> mVisiblePages = new ArrayList<>();
    private final GestureDetector mGestureDetector;
    private final int mMinZoom = 1;
    private final ScaleGestureDetector mScaleDetector;
    private final Matrix mMatrix;
    private final ObservableZoom mZoomObserver;
    private final ScaleTracker mScaleTracker;
    private final LayoutManager mLayoutManager;
    private final PdfRendererRecyclerViewListener mListener;
    private boolean mRequestedLayout = false;
    private float mMaxZoom = 5;
    private float mMaxPageResolution;
    private float mDistanceBetweenPages = 0;
    private int mWidth;
    private int mHeight;
    private int mCurrentItemPosition = -1;
    private int mPendingScrollIndex = -1;
    private String mSource = "";
    private String mPendingScrollSource = "";
    private int mSourceUpdateGeneration;
    private boolean mSourceUpdatePending;
    private boolean mPendingSinglePage;
    private boolean mSinglePage;
    /** The touch began while the list was still moving: it stops the list and is not a tap. */
    private boolean mTouchStoppedScroll;

    public PdfRendererRecyclerView(@NonNull Context context, PdfRendererRecyclerViewListener listener) {
        super(context);

        mZoomObserver = new ObservableZoom(mMinZoom);
        mScaleTracker = new ScaleTracker(mMinZoom, mMaxZoom);

        mLayoutManager = new LayoutManager(context);
        mLayoutManager.setOrientation(LinearLayoutManager.VERTICAL);

        var adapter = new PdfRendererAdapter();

        this.setLayoutManager(mLayoutManager);
        this.setAdapter(adapter);
        this.addOnScrollListener(new OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                dispatchPageChangeEvent();
                onViewportChanged();
            }
        });

        mListener = listener;
        mMatrix = new Matrix();
        mScaleDetector = new ScaleGestureDetector(getContext(), new ScaleListener());
        mGestureDetector = new GestureDetector(context, new GestureListener());

        this.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        this.setClipToOutline(true);

        // Before the content helper, which keeps this delegate for the list itself.
        this.setAccessibilityDelegateCompat(new PdfHostAccessibilityDelegate(this));
        mContentManager = new PdfContentManager(mSessionLock, this::onPageContentReady);
        mSearch = new PdfSearchController(new SearchHost(), mContentManager);
        if (PdfContentManager.isEnabled()) {
            mAccessibilityHelper = new PdfAccessibilityHelper(this, this, mContentManager,
                    getCompatAccessibilityDelegate());
            ViewCompat.setAccessibilityDelegate(this, mAccessibilityHelper);
        } else {
            mAccessibilityHelper = null;
        }
    }

    private void onPageContentReady() {
        invalidateAccessibilityContent();
    }

    private void invalidateAccessibilityContent() {
        if (mAccessibilityHelper != null) {
            mAccessibilityHelper.invalidateContent();
        }
    }

    // region Accessibility

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (mAccessibilityHelper == null) return;

        var manager = getAccessibilityManager();
        manager.addAccessibilityStateChangeListener(mAccessibilityStateListener);
        onAccessibilityStateChanged(manager.isEnabled());
    }

    @Override
    protected void onDetachedFromWindow() {
        getAccessibilityManager().removeAccessibilityStateChangeListener(mAccessibilityStateListener);
        super.onDetachedFromWindow();
    }

    private AccessibilityManager getAccessibilityManager() {
        return (AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
    }

    /**
     * Page text is read only while an accessibility service is on: screen readers, Select to
     * Speak, Switch Access and UI test tools. Without one, only links are read, for taps.
     */
    private void onAccessibilityStateChanged(boolean enabled) {
        mContentManager.setReadText(enabled);
        onViewportChanged();
    }

    @Override
    protected boolean dispatchHoverEvent(MotionEvent event) {
        return (mAccessibilityHelper != null && mAccessibilityHelper.dispatchHoverEvent(event))
                || super.dispatchHoverEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return (mAccessibilityHelper != null && mAccessibilityHelper.dispatchKeyEvent(event))
                || super.dispatchKeyEvent(event);
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, @Nullable Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        if (mAccessibilityHelper != null) {
            mAccessibilityHelper.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        }
    }

    // endregion

    private void onViewportChanged() {
        if (!PdfContentManager.isEnabled()) return;
        var first = mLayoutManager.findFirstVisibleItemPosition();
        var last = mLayoutManager.findLastVisibleItemPosition();
        mContentManager.setVisibleRange(first, last);

        // Pages re-attached from the view cache are not bound again, so ask for them here.
        if (first >= 0) {
            for (var i = first; i <= last; i++) {
                mContentManager.request(i);
            }
        }
        invalidateAccessibilityContent();
    }

    // region PdfAccessibilityHelper.Host

    @Override
    public void collectVisiblePages(List<PdfVisiblePage> out) {
        out.clear();
        for (var i = 0; i < getChildCount(); i++) {
            var holder = getChildViewHolder(getChildAt(i));
            if (!(holder instanceof PdfRendererAdapter.ViewHolder)) continue;

            var page = ((PdfRendererAdapter.ViewHolder) holder).getVisiblePage(mMatrix);
            if (page != null) {
                out.add(page);
            }
        }
    }

    @Override
    public int getPageCount() {
        var adapter = getAdapter();
        return adapter == null ? 0 : adapter.getItemCount();
    }

    @Override
    public void onLinkActivated(PdfPageContent.Link link) {
        if (link.url != null) {
            mListener.onLinkPress(this, link.url);
            return;
        }
        if (mSinglePage || link.destinationPage >= getPageCount()) return;
        scrollToPage(link.destinationPage);
    }

    // endregion

    /** The link under a point of this view, if its page content is already known. */
    @Nullable
    private PdfPageContent.Link findLinkAt(float x, float y) {
        if (!PdfContentManager.isEnabled()) return null;
        collectVisiblePages(mVisiblePages);
        for (var page : mVisiblePages) {
            if (!page.hostBounds.contains(x, y)) continue;

            var content = mContentManager.get(page.pageIndex);
            var hostToPage = new Matrix();
            if (content == null || !page.pageToHost.invert(hostToPage)) return null;

            var point = new float[]{x, y};
            hostToPage.mapPoints(point);
            return content.findLinkAt(point[0], point[1]);
        }
        return null;
    }

    // region Search

    public void search(int requestId, String query, boolean highlight, int maxResults, String source) {
        mSearch.search(requestId, query, highlight, maxResults, source);
    }

    /** Marks a match of the last search and scrolls it to a third of the view height. */
    public void focusSearchMatch(int index) {
        var match = mSearch.focus(index);
        if (match == null || mSinglePage) return;

        var top = match.rects.isEmpty() ? 0 : match.rects.get(0).top;
        var pixelsPerPoint = mWidth / match.pageWidth;
        resetZoom();
        mLayoutManager.scrollToPositionWithOffset(match.pageIndex, Math.round(mHeight / 3f - top * pixelsPerPoint));
        forceRequestLayout();
    }

    public void clearSearch() {
        mSearch.clear();
    }

    private void drawSearchHighlights(Canvas canvas) {
        if (!mSearch.hasHighlights()) return;

        collectVisiblePages(mVisiblePages);
        mSearch.draw(canvas, mVisiblePages);
    }

    private final class SearchHost implements PdfSearchController.Host {
        @Override
        public String getSource() {
            return mSource;
        }

        @Override
        public boolean isLoadingSource() {
            return mSourceUpdatePending;
        }

        @Override
        public boolean isDocumentOpen() {
            var adapter = (PdfRendererAdapter) getAdapter();
            return adapter != null && adapter.isOpen();
        }

        @Override
        public void onSearchDone(int requestId, PdfSearchStatus status, @Nullable PdfSearchResult result) {
            mListener.onSearchResult(PdfRendererRecyclerView.this, requestId, status, result);
        }

        @Override
        public void onHighlightsChanged() {
            invalidate();
        }
    }

    // endregion

    /** Releases the document. Called when React Native drops the view. */
    public void close() {
        mSourceUpdateGeneration++;
        mSearch.close();
        var adapter = (PdfRendererAdapter) getAdapter();
        if (adapter != null) {
            adapter.close();
        }
    }

    public void setDistanceBetweenPages(float distanceBetweenPages) {
        mDistanceBetweenPages = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                distanceBetweenPages,
                Resources.getSystem().getDisplayMetrics()
        );
    }

    public void setMaxPageResolution(float maxPageResolution) {
        this.mMaxPageResolution = maxPageResolution;
    }

    private void setMaxZoom(float maxZoom) {
        this.mMaxZoom = maxZoom;
        mScaleTracker.setMaxScale(maxZoom);

        /*
         * Lowering the cap below the zoom already applied would leave the matrix above
         * the new limit: the view would keep drawing the old zoom while the reported
         * scale, which is clamped, stopped describing it. Bring the matrix down now.
         */
        var values = new float[9];
        mMatrix.getValues(values);
        if (values[Matrix.MSCALE_X] > mMaxZoom) {
            validateMatrixLimits();
            postInvalidateOnAnimation();
            dispatchScaleChangeEvent();
            mZoomObserver.setZoom(mMaxZoom);
        }
    }

    /**
     * Reports the effective scale to JavaScript. Must be called only once the matrix
     * holds a value inside the allowed range, either because
     * {@link #validateMatrixLimits()} just ran or because the scale was reset to a
     * known-valid one.
     * <p>
     * This is intentionally separate from {@link ObservableZoom}, which stays on its
     * gesture-end cadence because every notification re-renders the visible page bitmaps.
     */
    private void dispatchScaleChangeEvent() {
        var values = new float[9];
        mMatrix.getValues(values);

        dispatchScaleChangeEvent(values[Matrix.MSCALE_X]);
    }

    /**
     * Reports a zoom level that is already known, for the paths that set it rather
     * than read it back from the matrix.
     */
    private void dispatchScaleChangeEvent(float scale) {
        if (mScaleTracker.shouldDispatch(scale)) {
            mListener.onScaleChange(this, mScaleTracker.getScale());
        }
    }

    private void dispatchPageChangeEvent() {
        if (mSourceUpdatePending) return;

        var newPosition = mLayoutManager.findLastCompletelyVisibleItemPosition();
        if (newPosition < 0) newPosition = mLayoutManager.findLastVisibleItemPosition();

        if (newPosition != mCurrentItemPosition) {
            mCurrentItemPosition = newPosition;

            var adapter = (PdfRendererAdapter) getAdapter();
            if (adapter == null) return;

            mListener.onPageChange(this, newPosition, adapter.getItemCount());
        }
    }

    /**
     * Opens the local PDF at {@code source} on the next frame, so a burst of prop updates loads
     * it once. An empty source closes the document. Failures are reported through
     * {@link PdfRendererRecyclerViewListener#onError}.
     */
    public void loadSource(@Nullable String source, @Nullable String password, int initialPageIndex,
                           boolean singlePage, float maxZoom) {
        if (TextUtils.isEmpty(source)) {
            postSourceUpdate("", singlePage, () -> {
                closeDocument();
                mSearch.onSourceReady();
            });
            return;
        }

        var file = new File(source.replaceFirst("^file:/*", "/"));
        postSourceUpdate(source, singlePage, () -> {
            setSinglePage(singlePage);
            setMaxZoom(maxZoom);
            setOverScrollMode(singlePage ? View.OVER_SCROLL_NEVER : View.OVER_SCROLL_IF_CONTENT_SCROLLS);
            try {
                updateSource(file, initialPageIndex, password);
            } catch (IOException | SecurityException e) {
                Log.w(TAG, "Error opening the PDF", e);
                closeDocument();
                mSearch.onSourceFailed();
                // The renderers throw SecurityException for a missing or wrong password.
                mListener.onError(this, e instanceof SecurityException ? ERROR_REASON_PASSWORD : ERROR_REASON_INVALID);
            }
        });
    }

    private void closeDocument() {
        var adapter = (PdfRendererAdapter) getAdapter();
        if (adapter == null) return;

        adapter.close();
        adapter.notifyDataSetChanged();
    }

    private void postSourceUpdate(String source, boolean singlePage, Runnable sourceUpdate) {
        if (source.isEmpty() || (!mPendingScrollSource.isEmpty() && !mPendingScrollSource.equals(source))) {
            mPendingScrollIndex = -1;
            mPendingScrollSource = "";
        }
        mSource = source;
        if (mPendingScrollIndex != -1) mPendingScrollSource = source;
        mSearch.onSourceChanging(source);
        var generation = ++mSourceUpdateGeneration;
        mSourceUpdatePending = true;
        mPendingSinglePage = singlePage;

        post(() -> {
            if (generation != mSourceUpdateGeneration) return;
            mSourceUpdatePending = false;
            sourceUpdate.run();
        });
    }

    private void updateSource(File file, int initialPageIndex, @Nullable String password) throws IOException {
        mCurrentItemPosition = -1;
        var pendingScrollIndex = -1;
        if (mPendingScrollSource.equals(mSource)) {
            pendingScrollIndex = mPendingScrollIndex;
            mPendingScrollIndex = -1;
            mPendingScrollSource = "";
        }
        var adapter = (PdfRendererAdapter) getAdapter();
        if (adapter == null) return;
        adapter.close();
        adapter.updateSource(file, password);
        adapter.notifyDataSetChanged();
        mSearch.onSourceReady();
        var itemCount = adapter.getItemCount();
        var hasPendingIndex = pendingScrollIndex >= 0 && pendingScrollIndex < itemCount;
        var targetIndex = hasPendingIndex ? pendingScrollIndex : initialPageIndex;
        if (mSinglePage || targetIndex < 0 || targetIndex >= itemCount) {
            targetIndex = 0;
        }
        if (!mSinglePage && (targetIndex > 0 || hasPendingIndex)) {
            resetZoom();
        }
        mLayoutManager.scrollToPositionWithOffset(targetIndex, 0);
        forceRequestLayout();
        post(this::dispatchPageChangeEvent);
    }

    public void scrollToIndex(int index, @Nullable String source) {
        if (index < 0 || source == null) return;
        if (!source.equals(mSource)) {
            if (!source.isEmpty()) {
                mPendingScrollIndex = index;
                mPendingScrollSource = source;
            }
            return;
        }

        var adapter = (PdfRendererAdapter) getAdapter();
        if (adapter == null) return;

        var itemCount = adapter.getItemCount();
        if (mSourceUpdatePending || itemCount == 0) {
            if (!mPendingSinglePage) {
                mPendingScrollIndex = index;
                mPendingScrollSource = source;
            }
            return;
        }
        if (mSinglePage || index >= itemCount) return;

        scrollToPage(index);
    }

    /** Shared by {@link #scrollToIndex} and internal links. */
    private void scrollToPage(int index) {
        resetZoom();
        mLayoutManager.scrollToPositionWithOffset(index, 0);
        forceRequestLayout();
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        canvas.save();
        canvas.concat(mMatrix);
        try {
            super.dispatchDraw(canvas);
        } catch (Exception ex) {
            Log.e(TAG, "Error dispatching draw", ex);
        }
        canvas.restore();
        drawSearchHighlights(canvas);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        mWidth = MeasureSpec.getSize(widthMeasureSpec);
        mHeight = MeasureSpec.getSize(heightMeasureSpec);
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        var scale = mWidth > 0 && mHeight > 0
                ? Math.max(w / mWidth, h / mHeight)
                : 1;
        mMatrix.setScale(scale, scale);
        mMatrix.postTranslate((w - scale * mWidth) / 2f, (h - scale * mHeight) / 2f);

        /*
         * The matrix was just reset, so whatever zoom the user had applied is gone
         * (a device rotation is the common case). Report it, otherwise JavaScript
         * keeps the stale scale until the next gesture.
         *
         * The value above is a layout compensation factor from integer division, not
         * a zoom level, so the baseline is reported instead of reading the matrix back.
         */
        dispatchScaleChangeEvent(mMinZoom);
    }

    private boolean isScrollingInsideZoomedArea() {
        var values = new float[9];
        mMatrix.getValues(values);

        var scaleY = Math.min(Math.max(values[Matrix.MSCALE_Y], mMinZoom), mMaxZoom);
        var posY = values[Matrix.MTRANS_Y];

        var maxPosY = mHeight - mHeight * scaleY;

        return posY < 0 && posY > maxPosY;
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent e) {
        mScaleDetector.onTouchEvent(e);
        mGestureDetector.onTouchEvent(e);

        /*
         * Disables the RecyclerView scroll when scrolling inside zoomed area
         * https://github.com/douglasjunior/react-native-pdf-renderer/issues/3
         */
        if (isScrollingInsideZoomedArea()) {
            return true;
        }

        return super.onTouchEvent(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            mTouchStoppedScroll = getScrollState() != SCROLL_STATE_IDLE;
        }
        try {
            return super.onInterceptTouchEvent(ev);
        } catch (IllegalArgumentException ex) {
            Log.e(TAG, "Error intercepting touch event", ex);
        }
        return false;
    }

    public void forceRequestLayout() {
        mRequestedLayout = false;
        requestLayout();
    }

    private void validateMatrixLimits() {
        var values = new float[9];
        mMatrix.getValues(values);

        var scaleX = Math.min(Math.max(values[Matrix.MSCALE_X], mMinZoom), mMaxZoom);
        var posX = values[Matrix.MTRANS_X];

        var scaleY = Math.min(Math.max(values[Matrix.MSCALE_Y], mMinZoom), mMaxZoom);
        var posY = values[Matrix.MTRANS_Y];

        var maxPosX = mWidth - mWidth * scaleX;
        var maxPosY = mHeight - mHeight * scaleY;

        if (posX > 0.0f)
            posX = 0.0f;
        else if (posX < maxPosX)
            posX = maxPosX;

        if (posY > 0.0f)
            posY = 0.0f;
        else if (posY < maxPosY)
            posY = maxPosY;

        values[Matrix.MSCALE_X] = scaleX;
        values[Matrix.MTRANS_X] = posX;
        values[Matrix.MSCALE_Y] = scaleY;
        values[Matrix.MTRANS_Y] = posY;

        mMatrix.setValues(values);
        invalidateAccessibilityContent();
    }

    /**
     * Fix a problem with React Native layout
     * <a href="https://stackoverflow.com/a/49381907/2826279">Read more</a>
     */
    @SuppressLint("WrongCall")
    @Override
    public void requestLayout() {
        super.requestLayout();
        if (!mRequestedLayout) {
            mRequestedLayout = true;
            this.post(() -> {
                onLayout(false, getLeft(), getTop(), getRight(), getBottom());
            });
        }
    }

    private void setSinglePage(boolean singlePage) {
        this.mSinglePage = singlePage;
        if (mSinglePage) {
            resetZoom();
        }
    }

    private void resetZoom() {
        mMatrix.setScale(1, 1, 0, 0);
        validateMatrixLimits();
        postInvalidateOnAnimation();
        dispatchScaleChangeEvent();
        mZoomObserver.setZoom(1);
    }

    public interface PdfRendererRecyclerViewListener {
        void onPageChange(PdfRendererRecyclerView target, int position, int total);

        void onScaleChange(PdfRendererRecyclerView target, float scale);

        void onLinkPress(PdfRendererRecyclerView target, String url);

        void onSearchResult(PdfRendererRecyclerView target, int requestId, PdfSearchStatus status,
                            @Nullable PdfSearchResult result);

        void onError(PdfRendererRecyclerView target, String reason);
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            var values = new float[9];
            mMatrix.getValues(values);

            var zoom = values[Matrix.MSCALE_X];
            var factor = detector.getScaleFactor();

            if (zoom >= mMaxZoom && factor > 1) {
                return false;
            }

            mMatrix.postScale(factor, factor, getWidth() / 2f, getHeight() / 2f);
            validateMatrixLimits();
            postInvalidateOnAnimation();
            dispatchScaleChangeEvent();

            return true;
        }

        @Override
        public void onScaleEnd(@NonNull ScaleGestureDetector detector) {
            super.onScaleEnd(detector);

            var values = new float[9];
            mMatrix.getValues(values);
            var zoom = values[Matrix.MSCALE_X];

            mZoomObserver.setZoom(zoom);
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
            if (mTouchStoppedScroll) return false;

            var link = findLinkAt(e.getX(), e.getY());
            if (link == null) return false;
            onLinkActivated(link);
            return true;
        }

        @Override
        public boolean onScroll(MotionEvent e1, @NonNull MotionEvent e2, float dX, float dY) {
            mMatrix.postTranslate(-dX, -dY);
            validateMatrixLimits();
            postInvalidateOnAnimation();
            return true;
        }

        @Override
        public boolean onDoubleTap(@NonNull MotionEvent e) {
            if (e.getPointerCount() > 1) {
                return false;
            }

            var values = new float[9];
            mMatrix.getValues(values);

            var currentZoom = values[Matrix.MSCALE_X];
            var newZoom = currentZoom > mMinZoom ? mMinZoom : mMaxZoom;
            var centerX = getWidth() / 2f;
            var centerY = getHeight() / 2f;

            mMatrix.setScale(newZoom, newZoom, centerX, centerY);
            mMatrix.postTranslate(centerX - e.getX(), centerY - e.getY());

            validateMatrixLimits();

            postInvalidateOnAnimation();
            dispatchScaleChangeEvent();

            mZoomObserver.setZoom(newZoom);
            return true;
        }
    }

    class PdfRendererAdapter extends Adapter<PdfRendererAdapter.ViewHolder> {
        private PdfSession mSession;
        private int mPageCount;

        public void updateSource(File file, @Nullable String password) throws IOException {
            var session = PdfSession.open(file, password);
            mSessionLock.lock();
            try {
                mSession = session;
                mPageCount = session.getPageCount();
            } finally {
                mSessionLock.unlock();
            }
            mContentManager.setSession(session);
        }

        boolean isOpen() {
            return mSession != null;
        }

        public void close() {
            mContentManager.setSession(null);
            mSessionLock.lock();
            try {
                if (mSession != null) {
                    mSession.close();
                    mSession = null;
                }
                mPageCount = 0;
            } finally {
                mSessionLock.unlock();
            }
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            var imageView = new ImageView(parent.getContext());
            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            imageView.setBackgroundColor(Color.WHITE);
            if (mAccessibilityHelper != null) {
                // The page content is exposed through the virtual nodes of the list instead.
                imageView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            var params = new LayoutParams(LayoutParams.MATCH_PARENT, 0);
            imageView.setLayoutParams(params);
            return new ViewHolder(imageView);
        }

        @Override
        public void onViewDetachedFromWindow(@NonNull ViewHolder holder) {
            super.onViewDetachedFromWindow(holder);
            holder.detachFromWindow();
        }

        @Override
        public void onViewAttachedToWindow(@NonNull ViewHolder holder) {
            super.onViewAttachedToWindow(holder);
            holder.attachFromWindow();
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            if (mSession == null) return;
            holder.update(position, mZoomObserver.getZoom());
        }

        @Override
        public int getItemCount() {
            if (mSession == null) return 0;
            if (mSinglePage) {
                return Math.min(mPageCount, 1);
            }
            return mPageCount;
        }

        public class ViewHolder extends RecyclerView.ViewHolder {
            private final PdfVisiblePage mVisiblePage = new PdfVisiblePage();
            private final Runnable mRetryUpdate = this::retryUpdate;
            private int mRenderedPosition = NO_POSITION;
            private int mRetryPosition = NO_POSITION;
            private float mRetryZoom;
            private ObservableZoom.ZoomChangeListener zoomListener;
            private int mPageWidth;
            private int mPageHeight;

            public ViewHolder(ImageView imageView) {
                super(imageView);
            }

            public ImageView getImageView() {
                return (ImageView) this.itemView;
            }

            /** Where this page is drawn, or null while it has no bitmap. */
            @Nullable
            PdfVisiblePage getVisiblePage(Matrix zoomMatrix) {
                var position = getLayoutPosition();
                var drawable = getImageView().getDrawable();
                if (position == NO_POSITION || mPageWidth <= 0 || mPageHeight <= 0 || drawable == null) return null;
                if (drawable.getIntrinsicWidth() <= 0 || drawable.getIntrinsicHeight() <= 0) return null;

                var imageView = getImageView();
                var pageToHost = mVisiblePage.pageToHost;
                pageToHost.setScale(
                        drawable.getIntrinsicWidth() / (float) mPageWidth,
                        drawable.getIntrinsicHeight() / (float) mPageHeight
                );
                pageToHost.postConcat(imageView.getImageMatrix());
                pageToHost.postTranslate(
                        itemView.getLeft() + imageView.getPaddingLeft(),
                        itemView.getTop() + imageView.getPaddingTop()
                );
                pageToHost.postConcat(zoomMatrix);
                mVisiblePage.update(position, mPageWidth, mPageHeight);
                return mVisiblePage;
            }

            private @NonNull Bitmap createBitmap(float newZoom, int pageWidth, int pageHeight) {
                // We need to take account of these points to avoid low quality image on large screen:
                // - target DPI resolution
                // - PDF print default resolution (72dpi)
                // see https://stackoverflow.com/a/32327174/2826279
                var scaledPageWidth = Math.round(getResources().getDisplayMetrics().densityDpi * pageWidth * newZoom / 72);
                var scaledPageHeight = Math.round(getResources().getDisplayMetrics().densityDpi * pageHeight * newZoom / 72);

                float scalingFactor = Math.min(
                        mMaxPageResolution / scaledPageWidth,
                        mMaxPageResolution / scaledPageHeight
                );

                float zoomFactor = Math.min(newZoom, scalingFactor);

                var bitmap = Bitmap.createBitmap(
                        Math.round(scaledPageWidth * zoomFactor),
                        Math.round(scaledPageHeight * zoomFactor),
                        Bitmap.Config.ARGB_8888
                );
                // Fill the bitmap with white color by default to prevent issues with transparent PDFs
                bitmap.eraseColor(Color.WHITE);
                return bitmap;
            }

            public void update(int position, float newZoom) {
                itemView.removeCallbacks(mRetryUpdate);
                if (!mSessionLock.tryLock()) {
                    scheduleRetry(position, newZoom);
                    return;
                }
                try {
                    updateLocked(position, newZoom);
                } finally {
                    mSessionLock.unlock();
                }
                mRenderedPosition = position;
                mContentManager.request(position);
            }

            /** A background read holds the renderer for one page at most: try again next frame. */
            private void scheduleRetry(int position, float newZoom) {
                if (mRenderedPosition != position) {
                    // A recycled holder still shows its previous page.
                    getImageView().setImageDrawable(null);
                }
                mRetryPosition = position;
                mRetryZoom = newZoom;
                itemView.postOnAnimation(mRetryUpdate);
            }

            private void retryUpdate() {
                if (getBindingAdapterPosition() == mRetryPosition) {
                    update(mRetryPosition, mRetryZoom);
                }
            }

            private void updateLocked(int position, float newZoom) {
                if (mSession == null) return;
                try (var page = mSession.openPage(position)) {
                    var pageWidth = page.getWidth();
                    var pageHeight = page.getHeight();
                    mPageWidth = pageWidth;
                    mPageHeight = pageHeight;
                    var bitmap = createBitmap(newZoom, pageWidth, pageHeight);

                    page.render(bitmap);

                    var imageView = getImageView();
                    imageView.setImageBitmap(bitmap);

                    var lp = (LayoutParams) imageView.getLayoutParams();
                    lp.width = LayoutParams.MATCH_PARENT;

                    if (mSinglePage) {
                        lp.height = LayoutParams.MATCH_PARENT;
                        lp.setMargins(0, 0, 0, 0);
                    } else {
                        lp.height = Math.round(((float) mWidth / (float) pageWidth) * (float) pageHeight);
                        lp.setMargins(0, 0, 0, (int) mDistanceBetweenPages);
                    }
                    imageView.setLayoutParams(lp);
                } catch (Exception e) {
                    // Prevents the app from crashing if the adapter tries to render a page when the view is detached
                    // https://github.com/douglasjunior/react-native-pdf-renderer/issues/52
                    if (BuildConfig.DEBUG) {
                        // noinspection CallToPrintStackTrace
                        e.printStackTrace();
                    }
                }
            }

            public void detachFromWindow() {
                if (zoomListener != null) {
                    mZoomObserver.removeListener(zoomListener);
                    zoomListener = null;
                }
            }

            public void attachFromWindow() {
                detachFromWindow();
                zoomListener = newZoom -> {
                    var position = getLayoutPosition();
                    if (position == NO_POSITION) return;
                    if (position < mLayoutManager.findFirstVisibleItemPosition()
                            || position > mLayoutManager.findLastVisibleItemPosition()) return;
                    update(position, newZoom);
                };
                mZoomObserver.addListener(zoomListener);
            }
        }
    }

    class LayoutManager extends LinearLayoutManager {
        public LayoutManager(Context context) {
            super(context);
        }

        @Override
        public int scrollVerticallyBy(int dy, Recycler recycler, State state) {
            try {
                /*
                 * Reduces the scroll speed when zoomed
                 * https://github.com/douglasjunior/react-native-pdf-renderer/issues/3
                 */

                var values = new float[9];
                mMatrix.getValues(values);

                var scaleY = values[Matrix.MSCALE_Y];
                var dyWithScale = Math.round(dy / scaleY);

                return super.scrollVerticallyBy(dyWithScale, recycler, state);
            } catch (Exception e) {
                if (BuildConfig.DEBUG) {
                    // noinspection CallToPrintStackTrace
                    e.printStackTrace();
                }
                // Fallback to default behavior in case of an error
                // https://github.com/douglasjunior/react-native-pdf-renderer/issues/52
                return super.scrollVerticallyBy(dy, recycler, state);
            }
        }
    }
}
