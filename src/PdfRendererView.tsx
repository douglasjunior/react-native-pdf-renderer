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

import React, {
  forwardRef,
  useCallback,
  useImperativeHandle,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import {
  NativeSyntheticEvent,
  StyleProp,
  StyleSheet,
  ViewStyle,
} from 'react-native';

import PdfRendererNative, {
  Commands,
  NativeParams,
} from './specs/RNPdfRendererViewNativeComponent';
import {
  PdfRendererViewSearchMatch,
  PdfRendererViewSearchOptions,
  useSearch,
} from './search';

export type PdfRendererViewPropsType = {
  testID?: string;
  /**
   * Styles to be applied to the View.
   *
   * Note: Border radius is not supported.
   */
  style?: StyleProp<ViewStyle>;
  /**
   * Path to a file stored on device.
   *
   * Ex.: `file:///path/to/file.pdf`
   */
  source?: string;
  /**
   * 0-based index of the page shown when the document opens.
   *
   * Read on mount and when `source` changes; changing only this prop does nothing.
   * Changing `singlePage` or `maxZoom` reloads the document on this page. Out-of-range
   * values and `singlePage` open the first page. Use `scrollToIndex` to navigate
   * an already open document.
   *
   * Default: 0
   */
  initialPageIndex?: number;
  /**
   * Distance in `DPI` between pages.
   *
   * Default: 16
   */
  distanceBetweenPages?: number;
  /**
   * Max zoom scale.
   *
   * Default: 5
   */
  maxZoom?: number;
  /**
   * (Android only)
   *
   * Max page resolution (width/height) in pixels when zooming.
   *
   * Defined to prevent Android crash when zooming too much: https://github.com/douglasjunior/react-native-pdf-renderer/issues/26
   *
   * Default: 2048
   */
  maxPageResolution?: number;
  /**
   *
   * Renders only the first page without scroll. (useful for display thumbnail).
   *
   * Default: false
   */
  singlePage?: boolean;
  /**
   * Password used to open a password-protected PDF. Ignored when the file does not need one.
   *
   * Supported on iOS and on Android 15+ (and Android 11-14 with recent Google Play system
   * updates). Elsewhere, and when the password is wrong, `onError` is invoked with
   * `reason: 'password'`.
   *
   * Changing it reloads the document.
   */
  password?: string;
  /**
   * (iOS only)
   *
   * Lets the user select and copy text with a long press. Android has no text selection.
   *
   * Default: true
   */
  selectable?: boolean;
  /**
   * Invoked when the user taps a link to a web page or any other URL (`mailto:`, `tel:`...).
   *
   * The library never opens the URL itself: open it with `Linking.openURL` if you want to.
   * Links to pages inside the document are followed automatically and do not invoke it.
   *
   * Android 15+ (and Android 11-14 with recent Google Play system updates) and iOS.
   *
   * @param event the link `url`
   */
  onLinkPress?: (event: PdfRendererViewLinkPressEventType) => void;
  /**
   * Invoked on pages scroll.
   *
   * @param page current page number
   * @param totalPages total pages number
   */
  onPageChange?: (page: number, totalPages: number) => void;
  /**
   * Invoked when the zoom scale changes: continuously during pinch gestures
   * and on double-tap zoom on both platforms. On iOS, zoom animations can also
   * report intermediate values; on Android, double-tap zoom reports the final
   * value at once.
   *
   * `1` is the unzoomed baseline: fit-to-width in multi-page mode and fit-to-center
   * in single-page mode on Android, or the fitted size provided by PDFKit on iOS.
   * The value never exceeds `maxZoom`.
   *
   * @param scale current zoom scale
   */
  onScaleChange?: (scale: number) => void;
  /**
   * Invoked when the PDF fails to load.
   *
   * `reason` tells why:
   * - `'password'`: the file requires a password that was not given or is wrong, or this
   *   device cannot open password-protected files (see `password`).
   * - `'invalid'`: the file is missing, unreadable, corrupted or not a PDF.
   *
   * @param event error details
   */
  onError?: (event: PdfRendererViewErrorEventType) => void;
};

export type PdfRendererViewRefType = {
  /**
   * Scrolls to the page at the given index, resetting the zoom first.
   *
   * The index is 0-based, the same `page` value reported by `onPageChange`:
   * `0` is the first page and `totalPages - 1` is the last one.
   *
   * Does nothing when the index is out of range or when `singlePage` is set.
   * When called before the document finishes loading, the scroll is applied
   * as soon as it loads.
   *
   * @param index 0-based page index
   */
  scrollToIndex: (index: number) => void;
  /**
   * Searches the whole document for `query`, ignoring case, and resolves with every match
   * in reading order. By default the matches are highlighted on the pages until
   * `clearSearch` is called, another search starts or the document changes.
   *
   * Rejects with a `PdfRendererViewSearchError` whose `reason` is `'unsupported'` when this
   * device cannot search, or `'cancelled'` when another search starts, `clearSearch` is
   * called, the document changes or the view unmounts first.
   *
   * iOS, Android 15+ and Android 11-14 with recent Google Play system updates.
   * Scanned pages have no text, so they never match.
   *
   * @param query text to look for
   * @param options search options
   */
  search: (
    query: string,
    options?: PdfRendererViewSearchOptions,
  ) => Promise<PdfRendererViewSearchMatch[]>;
  /**
   * Scrolls to a match of the last search, resetting the zoom first, and marks it with a
   * stronger highlight. The scroll is skipped when `singlePage` is set.
   *
   * Does nothing when the index is out of range.
   *
   * @param index index in the array resolved by `search`
   */
  focusSearchMatch: (index: number) => void;
  /**
   * Removes the highlights of the last search and cancels it if it is still running.
   */
  clearSearch: () => void;
};

type OnPageChangeEventType = {
  position: number;
  total: number;
};

export type PdfRendererViewLinkPressEventType = {
  url: string;
};

export type PdfRendererViewErrorEventType = {
  reason: 'password' | 'invalid';
};

type OnScaleChangeEventType = {
  scale: number;
};

const styles = StyleSheet.create({
  default: {
    backgroundColor: 'gray',
    flex: 1,
  },
});

const PdfRendererView = (
  {
    testID = undefined,
    onPageChange,
    onScaleChange,
    onError = undefined,
    onLinkPress,
    style,
    source,
    initialPageIndex = 0,
    singlePage = false,
    distanceBetweenPages = 16,
    maxZoom = 5,
    maxPageResolution = 2048,
    password,
    selectable = true,
  }: PdfRendererViewPropsType,
  ref: React.ForwardedRef<PdfRendererViewRefType>,
): React.JSX.Element => {
  const nativeRef = useRef<React.ComponentRef<typeof PdfRendererNative>>(null);
  const commandSource = useRef(source ?? '');
  const validInitialPageIndex =
    Number.isInteger(initialPageIndex) &&
    initialPageIndex >= 0 &&
    initialPageIndex <= 0x7fffffff
      ? initialPageIndex
      : 0;
  const [documentParams, setDocumentParams] = useState(() => ({
    source,
    initialPageIndex: validInitialPageIndex,
  }));

  if (documentParams.source !== source) {
    setDocumentParams({ source, initialPageIndex: validInitialPageIndex });
  }

  useLayoutEffect(() => {
    commandSource.current = source ?? '';
  }, [source]);

  const params: NativeParams = useMemo(
    () => ({
      ...documentParams,
      singlePage,
      maxZoom,
      password,
    }),
    [documentParams, singlePage, maxZoom, password],
  );

  const {
    search,
    focusSearchMatch,
    clearSearch,
    handleSearchResult,
    cancelPendingSearch,
  } = useSearch(nativeRef, params);

  useImperativeHandle(
    ref,
    () => ({
      scrollToIndex: (index: number) => {
        if (!nativeRef.current) {
          return;
        }
        Commands.scrollToIndex(nativeRef.current, index, commandSource.current);
      },
      search,
      focusSearchMatch,
      clearSearch,
    }),
    [search, focusSearchMatch, clearSearch],
  );

  const viewStyles: StyleProp<ViewStyle> = useMemo(
    () => [
      styles.default,
      style,
      {
        // See https://github.com/douglasjunior/react-native-pdf-renderer#limitations
        borderRadius: undefined,
      },
    ],
    [style],
  );

  const handlePageChange = useCallback(
    (event: NativeSyntheticEvent<OnPageChangeEventType>) => {
      onPageChange?.(event.nativeEvent.position, event.nativeEvent.total);
    },
    [onPageChange],
  );

  const handleScaleChange = useCallback(
    (event: NativeSyntheticEvent<OnScaleChangeEventType>) => {
      onScaleChange?.(event.nativeEvent.scale);
    },
    [onScaleChange],
  );

  const handleError = useCallback(
    (event: NativeSyntheticEvent<{ reason?: string }>) => {
      cancelPendingSearch();
      if (!onError && __DEV__) {
        console.warn(
          'react-native-pdf-renderer: An error occurred while rendering the PDF.',
          event.nativeEvent
        );
        return;
      }
      onError?.({
        reason:
          event.nativeEvent?.reason === 'password' ? 'password' : 'invalid',
      });
    },
    [onError, cancelPendingSearch],
  );

  const handleLinkPress = useCallback(
    (event: NativeSyntheticEvent<PdfRendererViewLinkPressEventType>) => {
      onLinkPress?.({ url: event.nativeEvent.url });
    },
    [onLinkPress],
  );

  return (
    <PdfRendererNative
      ref={nativeRef}
      testID={testID}
      maxPageResolution={maxPageResolution}
      distanceBetweenPages={distanceBetweenPages}
      selectable={selectable}
      style={viewStyles}
      params={params}
      onPageChange={handlePageChange}
      onScaleChange={handleScaleChange}
      onError={handleError}
      onLinkPress={handleLinkPress}
      onSearchResult={handleSearchResult}
      // old architecture events for iOS, because iOS require unique names
      // @ts-ignore
      onRnPdfPageChange={handlePageChange}
      onRnPdfScaleChange={handleScaleChange}
      onRnPdfError={handleError}
      onRnPdfLinkPress={handleLinkPress}
      onRnPdfSearchResult={handleSearchResult}
    />
  );
};

export default forwardRef(PdfRendererView);
