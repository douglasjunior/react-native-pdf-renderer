// MIT License

// Copyright (c) 2025 Douglas Nassif Roma Junior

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

import static com.github.douglasjunior.reactNativePdfRenderer.PdfRendererViewManagerImpl.REACT_MODULE_NAME;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReadableMap;
import com.facebook.react.module.annotations.ReactModule;
import com.facebook.react.uimanager.SimpleViewManager;
import com.facebook.react.uimanager.ThemedReactContext;
import com.facebook.react.uimanager.UIManagerHelper;
import com.facebook.react.uimanager.ViewManagerDelegate;
import com.facebook.react.uimanager.annotations.ReactProp;
import com.facebook.react.uimanager.events.Event;
import com.facebook.react.uimanager.events.EventDispatcher;
import com.facebook.react.viewmanagers.RNPdfRendererViewManagerDelegate;
import com.facebook.react.viewmanagers.RNPdfRendererViewManagerInterface;
import com.github.douglasjunior.reactNativePdfRenderer.PdfRendererViewManagerImpl;

import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchMatch;

import java.util.List;
import java.util.Map;

@ReactModule(name = REACT_MODULE_NAME)
public class PdfRendererViewManager extends SimpleViewManager<PdfRendererRecyclerView> implements RNPdfRendererViewManagerInterface<PdfRendererRecyclerView>, PdfRendererRecyclerView.PdfRendererRecyclerViewListener {

    private final ReactApplicationContext mReactApplicationContext;
    private final ViewManagerDelegate<PdfRendererRecyclerView> mDelegate;

    public PdfRendererViewManager(ReactApplicationContext reactApplicationContext) {
        this.mReactApplicationContext = reactApplicationContext;
        this.mDelegate = new RNPdfRendererViewManagerDelegate<>(this);
    }

    @Nullable
    @Override
    protected ViewManagerDelegate<PdfRendererRecyclerView> getDelegate() {
        return mDelegate;
    }

    @NonNull
    @Override
    public String getName() {
        return REACT_MODULE_NAME;
    }

    @NonNull
    @Override
    protected PdfRendererRecyclerView createViewInstance(@NonNull ThemedReactContext themedReactContext) {
        return new PdfRendererRecyclerView(mReactApplicationContext, this);
    }

    @Nullable
    @Override
    public Map<String, Object> getExportedCustomBubblingEventTypeConstants() {
        return PdfRendererViewManagerImpl.getExportedCustomBubblingEventTypeConstants();
    }

    private void sendEvent(PdfRendererRecyclerView target, Event<?> event) {
        EventDispatcher eventDispatcher = UIManagerHelper.getEventDispatcherForReactTag(
                mReactApplicationContext,
                target.getId()
        );

        if (eventDispatcher != null) {
            eventDispatcher.dispatchEvent(
                    event
            );
        }
    }

    @Override
    public void onPageChange(PdfRendererRecyclerView target, int position, int total) {
        int surfaceId = UIManagerHelper.getSurfaceId(mReactApplicationContext);
        sendEvent(
                target,
                PdfRendererViewManagerImpl.createOnPageChangeEvent(surfaceId, target.getId(), position, total)
        );
    }

    @Override
    public void onScaleChange(PdfRendererRecyclerView target, float scale) {
        int surfaceId = UIManagerHelper.getSurfaceId(mReactApplicationContext);
        sendEvent(
                target,
                PdfRendererViewManagerImpl.createOnScaleChangeEvent(surfaceId, target.getId(), scale)
        );
    }

    @Override
    public void onLinkPress(PdfRendererRecyclerView target, String url) {
        int surfaceId = UIManagerHelper.getSurfaceId(mReactApplicationContext);
        sendEvent(
                target,
                PdfRendererViewManagerImpl.createOnLinkPressEvent(surfaceId, target.getId(), url)
        );
    }

    @Override
    public void onSearchResult(PdfRendererRecyclerView target, int requestId, @Nullable List<PdfSearchMatch> matches) {
        int surfaceId = UIManagerHelper.getSurfaceId(mReactApplicationContext);
        sendEvent(
                target,
                PdfRendererViewManagerImpl.createOnSearchResultEvent(surfaceId, target.getId(), requestId, matches)
        );
    }

    private void onError(PdfRendererRecyclerView target, String reason) {
        int surfaceId = UIManagerHelper.getSurfaceId(mReactApplicationContext);
        sendEvent(
                target,
                PdfRendererViewManagerImpl.createOnErrorEvent(surfaceId, target.getId(), reason)
        );
    }

    @Override
    public void onDropViewInstance(@NonNull PdfRendererRecyclerView view) {
        view.close();
        super.onDropViewInstance(view);
    }

    @ReactProp(name = "maxPageResolution")
    @Override
    public void setMaxPageResolution(PdfRendererRecyclerView view, float value) {
        view.setMaxPageResolution(value);
    }

    @ReactProp(name = "distanceBetweenPages")
    @Override
    public void setDistanceBetweenPages(PdfRendererRecyclerView view, float value) {
        view.setDistanceBetweenPages(value);
    }

    @ReactProp(name = "selectable", defaultBoolean = true)
    @Override
    public void setSelectable(PdfRendererRecyclerView view, boolean value) {
        // Text selection is iOS only.
    }

    @ReactProp(name = "params")
    @Override
    public void setParams(PdfRendererRecyclerView view, @Nullable ReadableMap params) {
        PdfRendererViewManagerImpl.setParams(view, params, reason -> onError(view, reason));
    }

    @Override
    public void scrollToIndex(PdfRendererRecyclerView view, int index, String source) {
        view.scrollToIndex(index, source);
    }

    @Override
    public void search(PdfRendererRecyclerView view, int requestId, String query, boolean highlight) {
        view.search(requestId, query, highlight);
    }

    @Override
    public void focusSearchMatch(PdfRendererRecyclerView view, int index) {
        view.focusSearchMatch(index);
    }

    @Override
    public void clearSearch(PdfRendererRecyclerView view) {
        view.clearSearch();
    }
}
