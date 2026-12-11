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

import { RefObject, useCallback, useEffect, useMemo, useRef } from 'react';
import { NativeSyntheticEvent } from 'react-native';

import PdfRendererNative, {
  Commands,
} from './specs/RNPdfRendererViewNativeComponent';

/** One occurrence of the query, in reading order. */
export type PdfRendererViewSearchMatch = {
  /** 0-based index of the page. */
  page: number;
  /** One rectangle per line of the match. */
  rects: PdfRendererViewSearchRect[];
};

/** In PDF points, from the top-left corner of the page as it is displayed. */
export type PdfRendererViewSearchRect = {
  x: number;
  y: number;
  width: number;
  height: number;
};

export type PdfRendererViewSearchOptions = {
  /**
   * Highlights every match on the pages.
   *
   * Default: true
   */
  highlight?: boolean;
  /**
   * Stops the search after this many matches, in reading order. When the result has exactly
   * this many matches, the document may have more. Must be a positive integer.
   *
   * Default: no limit
   */
  maxResults?: number;
};

/** What native code receives for "no limit": codegen has no optional command arguments. */
const NO_RESULT_LIMIT = 0;

const isValidResultLimit = (maxResults: number | undefined) =>
  maxResults === undefined || (Number.isInteger(maxResults) && maxResults > 0);

export type PdfRendererViewSearchErrorReason = 'unsupported' | 'cancelled';

export class PdfRendererViewSearchError extends Error {
  /**
   * - `'unsupported'`: this device cannot search.
   * - `'cancelled'`: a new search started, `clearSearch` was called, the document changed,
   *   reloaded or failed to open, no document was open, or the view was unmounted before the
   *   search finished.
   */
  readonly reason: PdfRendererViewSearchErrorReason;

  constructor(reason: PdfRendererViewSearchErrorReason) {
    super(
      reason === 'unsupported'
        ? 'Search is not supported on this device.'
        : 'The search was cancelled.',
    );
    this.name = 'PdfRendererViewSearchError';
    this.reason = reason;
  }
}

type SearchResultEventType = {
  requestId: number;
  status: string;
  /** JSON, one array per match: `[page, x, y, width, height, ...]`, four numbers per line. */
  matches: string;
};

const RECT_LENGTH = 4;

const decodeMatches = (json: string): PdfRendererViewSearchMatch[] =>
  (JSON.parse(json) as number[][]).map(match => {
    const rects: PdfRendererViewSearchRect[] = [];
    for (let i = 1; i < match.length; i += RECT_LENGTH) {
      rects.push({
        x: match[i],
        y: match[i + 1],
        width: match[i + 2],
        height: match[i + 3],
      });
    }
    return { page: match[0], rects };
  });

type PendingSearch = {
  resolve: (matches: PdfRendererViewSearchMatch[]) => void;
  reject: (error: PdfRendererViewSearchError) => void;
};

type NativeRef = RefObject<React.ComponentRef<typeof PdfRendererNative> | null>;

/**
 * Fabric view commands cannot return values (unlike TurboModule methods): each search sends a request id and the native view
 * answers every request with one `onSearchResult` event carrying it, also when the request
 * is cancelled. The request names the document it was made for, so the native view can wait
 * for that document when the command arrives before the props that open it.
 */
export const useSearch = (
  nativeRef: NativeRef,
  commandSource: RefObject<string>,
) => {
  const nextRequestId = useRef(1);
  const pendingSearches = useRef(new Map<number, PendingSearch>());

  useEffect(() => {
    const searches = pendingSearches.current;
    return () => {
      searches.forEach(pending =>
        pending.reject(new PdfRendererViewSearchError('cancelled')),
      );
      searches.clear();
    };
  }, []);

  const search = useCallback(
    (
      query: string,
      { highlight = true, maxResults }: PdfRendererViewSearchOptions = {},
    ) =>
      new Promise<PdfRendererViewSearchMatch[]>((resolve, reject) => {
        if (!isValidResultLimit(maxResults)) {
          reject(
            new RangeError(
              `maxResults must be a positive integer, received ${maxResults}.`,
            ),
          );
          return;
        }
        const view = nativeRef.current;
        if (!view) {
          reject(new PdfRendererViewSearchError('cancelled'));
          return;
        }
        if (query.length === 0) {
          Commands.clearSearch(view);
          resolve([]);
          return;
        }

        const requestId = nextRequestId.current++;
        pendingSearches.current.set(requestId, { resolve, reject });
        Commands.search(
          view,
          requestId,
          query,
          highlight,
          maxResults ?? NO_RESULT_LIMIT,
          commandSource.current,
        );
      }),
    [nativeRef, commandSource],
  );

  const focusSearchMatch = useCallback(
    (index: number) => {
      if (nativeRef.current) {
        Commands.focusSearchMatch(nativeRef.current, index);
      }
    },
    [nativeRef],
  );

  const clearSearch = useCallback(() => {
    if (nativeRef.current) {
      Commands.clearSearch(nativeRef.current);
    }
  }, [nativeRef]);

  const handleSearchResult = useCallback(
    (event: NativeSyntheticEvent<SearchResultEventType>) => {
      const { requestId, status, matches } = event.nativeEvent;
      const pending = pendingSearches.current.get(requestId);
      if (!pending) {
        return;
      }

      pendingSearches.current.delete(requestId);
      if (status === 'found') {
        pending.resolve(decodeMatches(matches));
      } else {
        pending.reject(
          new PdfRendererViewSearchError(
            status === 'unsupported' ? 'unsupported' : 'cancelled',
          ),
        );
      }
    },
    [],
  );

  return useMemo(
    () => ({ search, focusSearchMatch, clearSearch, handleSearchResult }),
    [search, focusSearchMatch, clearSearch, handleSearchResult],
  );
};
