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

package com.github.douglasjunior.reactNativePdfRenderer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.facebook.react.bridge.ReactContext;
import com.facebook.react.bridge.ReadableMap;
import com.facebook.react.module.annotations.ReactModule;
import com.facebook.react.uimanager.SimpleViewManager;
import com.facebook.react.uimanager.ThemedReactContext;
import com.facebook.react.uimanager.UIManagerHelper;
import com.facebook.react.uimanager.ViewManagerDelegate;
import com.facebook.react.uimanager.events.Event;
import com.facebook.react.viewmanagers.RNPdfRendererViewManagerDelegate;
import com.facebook.react.viewmanagers.RNPdfRendererViewManagerInterface;
import com.github.douglasjunior.reactNativePdfRenderer.modules.PdfRendererRecyclerView;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchResult;
import com.github.douglasjunior.reactNativePdfRenderer.modules.search.PdfSearchStatus;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@ReactModule(name = PdfRendererViewManager.NAME)
public class PdfRendererViewManager extends SimpleViewManager<PdfRendererRecyclerView>
        implements RNPdfRendererViewManagerInterface<PdfRendererRecyclerView>,
        PdfRendererRecyclerView.PdfRendererRecyclerViewListener {
    public static final String NAME = "RNPdfRendererView";
    /** Builds search result payloads, which can be large, off the main thread. */
    private static final Executor SEARCH_EVENT_EXECUTOR =
            Executors.newSingleThreadExecutor(runnable -> new Thread(runnable, "PdfSearchEvents"));

    private final ViewManagerDelegate<PdfRendererRecyclerView> mDelegate = new RNPdfRendererViewManagerDelegate<>(this);

    @NonNull
    @Override
    public String getName() {
        return NAME;
    }

    @NonNull
    @Override
    protected ViewManagerDelegate<PdfRendererRecyclerView> getDelegate() {
        return mDelegate;
    }

    @NonNull
    @Override
    protected PdfRendererRecyclerView createViewInstance(@NonNull ThemedReactContext context) {
        return new PdfRendererRecyclerView(context, this);
    }

    @Override
    public void onDropViewInstance(@NonNull PdfRendererRecyclerView view) {
        view.close();
        super.onDropViewInstance(view);
    }

    // region Props

    @Override
    public void setParams(PdfRendererRecyclerView view, @Nullable ReadableMap params) {
        if (params == null) return;

        view.loadSource(
                optString(params, "source"),
                optString(params, "password"),
                hasValue(params, "initialPageIndex") ? params.getInt("initialPageIndex") : 0,
                params.getBoolean("singlePage"),
                (float) params.getDouble("maxZoom")
        );
    }

    @Override
    public void setMaxPageResolution(PdfRendererRecyclerView view, float value) {
        view.setMaxPageResolution(value);
    }

    @Override
    public void setDistanceBetweenPages(PdfRendererRecyclerView view, float value) {
        view.setDistanceBetweenPages(value);
    }

    @Override
    public void setSelectable(PdfRendererRecyclerView view, boolean value) {
        // Text selection is iOS only.
    }

    private static boolean hasValue(ReadableMap map, String key) {
        return map.hasKey(key) && !map.isNull(key);
    }

    @Nullable
    private static String optString(ReadableMap map, String key) {
        return hasValue(map, key) ? map.getString(key) : null;
    }

    // endregion

    // region Commands

    @Override
    public void scrollToIndex(PdfRendererRecyclerView view, int index, String source) {
        view.scrollToIndex(index, source);
    }

    @Override
    public void search(PdfRendererRecyclerView view, int requestId, String query, boolean highlight, int maxResults,
                       String source) {
        view.search(requestId, query, highlight, maxResults, source);
    }

    @Override
    public void focusSearchMatch(PdfRendererRecyclerView view, int index) {
        view.focusSearchMatch(index);
    }

    @Override
    public void clearSearch(PdfRendererRecyclerView view) {
        view.clearSearch();
    }

    // endregion

    // region Events

    @Override
    public void onPageChange(PdfRendererRecyclerView target, int position, int total) {
        dispatch(target, PdfRendererEvents.pageChange(surfaceId(target), target.getId(), position, total));
    }

    @Override
    public void onScaleChange(PdfRendererRecyclerView target, float scale) {
        dispatch(target, PdfRendererEvents.scaleChange(surfaceId(target), target.getId(), scale));
    }

    @Override
    public void onLinkPress(PdfRendererRecyclerView target, String url) {
        dispatch(target, PdfRendererEvents.linkPress(surfaceId(target), target.getId(), url));
    }

    /** A result can hold thousands of matches, so its payload is built off the main thread. */
    @Override
    public void onSearchResult(PdfRendererRecyclerView target, int requestId, PdfSearchStatus status,
                               @Nullable PdfSearchResult result) {
        var surfaceId = surfaceId(target);
        var viewId = target.getId();
        var context = UIManagerHelper.getReactContext(target);
        SEARCH_EVENT_EXECUTOR.execute(() ->
                dispatch(context, viewId, PdfRendererEvents.searchResult(surfaceId, viewId, requestId, status, result)));
    }

    @Override
    public void onError(PdfRendererRecyclerView target, String reason) {
        dispatch(target, PdfRendererEvents.error(surfaceId(target), target.getId(), reason));
    }

    private static int surfaceId(PdfRendererRecyclerView view) {
        return UIManagerHelper.getSurfaceId(view);
    }

    private static void dispatch(PdfRendererRecyclerView view, Event<?> event) {
        dispatch(UIManagerHelper.getReactContext(view), view.getId(), event);
    }

    private static void dispatch(ReactContext context, int viewId, Event<?> event) {
        var dispatcher = UIManagerHelper.getEventDispatcherForReactTag(context, viewId);
        if (dispatcher != null) {
            dispatcher.dispatchEvent(event);
        }
    }

    // endregion
}
