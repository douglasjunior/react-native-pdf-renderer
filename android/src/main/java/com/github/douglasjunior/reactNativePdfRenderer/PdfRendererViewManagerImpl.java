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

package com.github.douglasjunior.reactNativePdfRenderer;

import android.graphics.RectF;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.ReadableArray;
import com.facebook.react.bridge.ReadableMap;
import com.facebook.react.bridge.WritableArray;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.uimanager.events.Event;
import com.github.douglasjunior.reactNativePdfRenderer.modules.PdfRendererRecyclerView;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchMatch;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class PdfRendererViewManagerImpl {
    public static final String REACT_MODULE_NAME = "RNPdfRendererView";
    private static final String ON_PAGE_CHANGE_EVENT = "onPageChange";
    private static final String ON_SCALE_CHANGE_EVENT = "onScaleChange";
    private static final String ON_ERROR_EVENT = "onError";
    private static final String ON_LINK_PRESS_EVENT = "onLinkPress";
    private static final String ON_SEARCH_RESULT_EVENT = "onSearchResult";
    private static final String ERROR_REASON_PASSWORD = "password";
    private static final String ERROR_REASON_INVALID = "invalid";
    private static final String SCROLL_TO_INDEX_COMMAND = "scrollToIndex";
    private static final String SEARCH_COMMAND = "search";
    private static final String FOCUS_SEARCH_MATCH_COMMAND = "focusSearchMatch";
    private static final String CLEAR_SEARCH_COMMAND = "clearSearch";

    public static Map<String, Object> getExportedCustomBubblingEventTypeConstants() {
        return new HashMap<>() {{
            put(ON_PAGE_CHANGE_EVENT, new HashMap<>() {{
                put("phasedRegistrationNames", new HashMap<String, String>() {{
                    put("bubbled", ON_PAGE_CHANGE_EVENT);
                }});
            }});
            put(ON_SCALE_CHANGE_EVENT, new HashMap<>() {{
                put("phasedRegistrationNames", new HashMap<String, String>() {{
                    put("bubbled", ON_SCALE_CHANGE_EVENT);
                }});
            }});
            put(ON_ERROR_EVENT, new HashMap<>() {{
                put("phasedRegistrationNames", new HashMap<String, String>() {{
                    put("bubbled", ON_ERROR_EVENT);
                }});
            }});
            put(ON_LINK_PRESS_EVENT, new HashMap<>() {{
                put("phasedRegistrationNames", new HashMap<String, String>() {{
                    put("bubbled", ON_LINK_PRESS_EVENT);
                }});
            }});
            put(ON_SEARCH_RESULT_EVENT, new HashMap<>() {{
                put("phasedRegistrationNames", new HashMap<String, String>() {{
                    put("bubbled", ON_SEARCH_RESULT_EVENT);
                }});
            }});
        }};
    }

    public static void setParams(PdfRendererRecyclerView view, ReadableMap params, Consumer<String> errorCallback) {
        var source = params != null && params.hasKey("source") ? params.getString("source") : null;
        var singlePage = params != null && params.hasKey("singlePage") && params.getBoolean("singlePage");
        if (TextUtils.isEmpty(source)) {
            view.postSourceUpdate("", singlePage, null);
            return;
        }
        var maxZoom = params.hasKey("maxZoom") ? Double.valueOf(params.getDouble("maxZoom")).floatValue() : 5;
        var initialPageIndex = params.hasKey("initialPageIndex") && !params.isNull("initialPageIndex")
                ? params.getInt("initialPageIndex") : 0;
        var password = params.hasKey("password") && !params.isNull("password") ? params.getString("password") : null;
        var file = new File(source.replaceFirst("^file:/*", "/"));

        view.postSourceUpdate(source, singlePage, () -> {
            try {
                view.setSinglePage(singlePage);
                view.setMaxZoom(maxZoom);
                view.setOverScrollMode(singlePage ? View.OVER_SCROLL_NEVER : View.OVER_SCROLL_IF_CONTENT_SCROLLS);

                view.updateSource(file, initialPageIndex, password);
            } catch (IOException | SecurityException e) {
                if (BuildConfig.DEBUG) {
                    // noinspection CallToPrintStackTrace
                    e.printStackTrace();
                }
                // The renderers throw SecurityException for a missing or wrong password.
                errorCallback.accept(e instanceof SecurityException ? ERROR_REASON_PASSWORD : ERROR_REASON_INVALID);
            }
        });
    }

    public static void receiveCommand(PdfRendererRecyclerView view, String commandId, @Nullable ReadableArray args) {
        var argCount = args == null ? 0 : args.size();
        switch (commandId) {
            case SCROLL_TO_INDEX_COMMAND:
                if (argCount >= 2) view.scrollToIndex(args.getInt(0), args.getString(1));
                break;
            case SEARCH_COMMAND:
                if (argCount >= 3) view.search(args.getInt(0), args.getString(1), args.getBoolean(2));
                break;
            case FOCUS_SEARCH_MATCH_COMMAND:
                if (argCount >= 1) view.focusSearchMatch(args.getInt(0));
                break;
            case CLEAR_SEARCH_COMMAND:
                view.clearSearch();
                break;
        }
    }

    public static Event<?> createOnPageChangeEvent(int surfaceId, int targetId, int position, int total) {
        return new Event(surfaceId, targetId) {
            @NonNull
            @Override
            public String getEventName() {
                return ON_PAGE_CHANGE_EVENT;
            }

            @Override
            protected WritableMap getEventData() {
                var data = Arguments.createMap();
                data.putInt("position", position);
                data.putInt("total", total);
                return data;
            }
        };
    }

    public static Event<?> createOnScaleChangeEvent(int surfaceId, int targetId, float scale) {
        return new Event(surfaceId, targetId) {
            @NonNull
            @Override
            public String getEventName() {
                return ON_SCALE_CHANGE_EVENT;
            }

            @Override
            protected WritableMap getEventData() {
                var data = Arguments.createMap();
                data.putDouble("scale", scale);
                return data;
            }
        };
    }

    public static Event<?> createOnLinkPressEvent(int surfaceId, int targetId, String url) {
        return new Event(surfaceId, targetId) {
            @NonNull
            @Override
            public String getEventName() {
                return ON_LINK_PRESS_EVENT;
            }

            @Override
            protected WritableMap getEventData() {
                var data = Arguments.createMap();
                data.putString("url", url);
                return data;
            }
        };
    }

    public static Event<?> createOnErrorEvent(int surfaceId, int targetId, String reason) {
        return new Event(surfaceId, targetId) {
            @NonNull
            @Override
            public String getEventName() {
                return ON_ERROR_EVENT;
            }

            @Override
            protected WritableMap getEventData() {
                var data = Arguments.createMap();
                data.putString("reason", reason);
                return data;
            }
        };
    }

    /** {@code matches} is null when the device cannot search. */
    public static Event<?> createOnSearchResultEvent(int surfaceId, int targetId, int requestId,
                                                     @Nullable List<PdfSearchMatch> matches) {
        return new Event(surfaceId, targetId) {
            @NonNull
            @Override
            public String getEventName() {
                return ON_SEARCH_RESULT_EVENT;
            }

            @Override
            protected WritableMap getEventData() {
                var data = Arguments.createMap();
                data.putInt("requestId", requestId);
                data.putBoolean("supported", matches != null);
                data.putArray("matches", toSearchMatchArray(matches));
                return data;
            }
        };
    }

    private static WritableArray toSearchMatchArray(@Nullable List<PdfSearchMatch> matches) {
        var array = Arguments.createArray();
        if (matches == null) return array;

        for (var match : matches) {
            var rects = Arguments.createArray();
            for (var rect : match.rects) {
                rects.pushMap(toRectMap(rect));
            }
            var item = Arguments.createMap();
            item.putInt("page", match.pageIndex);
            item.putArray("rects", rects);
            array.pushMap(item);
        }
        return array;
    }

    private static WritableMap toRectMap(RectF rect) {
        var map = Arguments.createMap();
        map.putDouble("x", rect.left);
        map.putDouble("y", rect.top);
        map.putDouble("width", rect.width());
        map.putDouble("height", rect.height());
        return map;
    }
}
