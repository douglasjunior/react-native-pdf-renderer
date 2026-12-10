//  MIT License
//
//  Copyright (c) 2023 Douglas Nassif Roma Junior
//
//  Permission is hereby granted, free of charge, to any person obtaining a copy
//  of this software and associated documentation files (the "Software"), to deal
//  in the Software without restriction, including without limitation the rights
//  to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
//  copies of the Software, and to permit persons to whom the Software is
//  furnished to do so, subject to the following conditions:
//
//  The above copyright notice and this permission notice shall be included in all
//  copies or substantial portions of the Software.
//
//  THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
//  IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
//  FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
//  AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
//  LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
//  OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
//  SOFTWARE.
//
//  Created by Douglas Nassif Roma Junior on 08/03/23.
//

#import "RNPDFView.h"
#import "RNPDFSearch.h"

@interface RNPDFView () <PDFViewDelegate>
-(void) wakeScaleTracking:(id) sender;
-(void) onScaleFrame;
@end

@interface RNPDFScaleTracker : NSObject <UIGestureRecognizerDelegate>
@property (nonatomic, weak) RNPDFView *view;
@end

@implementation RNPDFScaleTracker
-(void) onScaleFrame {
    [self.view onScaleFrame];
}

-(void) wakeScaleTracking:(id) sender {
    [self.view wakeScaleTracking:sender];
}

-(BOOL) gestureRecognizer:(UIGestureRecognizer*) gesture
        shouldRecognizeSimultaneouslyWithGestureRecognizer:(UIGestureRecognizer*) otherGesture {
    return YES;
}
@end

@implementation RNPDFView {
    CADisplayLink * _scaleLink;
    RNPDFScaleTracker * _scaleTracker;
    NSUInteger _stableFrames;
    CGFloat _lastScale;
    BOOL _scaleReady;
    NSNumber *_pendingScrollIndex;
    NSString *_source;
    NSString *_pendingScrollSource;
    BOOL _waitingForDocumentLayout;
    BOOL _selectable;
    RNPDFSearch *_search;
    void (^_pendingSearch)(void);
    BOOL _documentLoading;
    NSArray<PDFSelection*> *_searchMatches;
    BOOL _searchHighlighted;
    NSInteger _focusedSearchMatch;
    NSUInteger _documentLoad;
    NSUInteger _loadingPageCount;
    PDFPage *_initialPage;
    float _initialPageMaxZoom;
}

NSNotificationName const RNPDFViewErrorNotification = @"RNPDFViewErrorNotification";
NSNotificationName const RNPDFViewScaleChangeNotification = @"RNPDFViewScaleChangeNotification";
NSNotificationName const RNPDFViewLinkPressNotification = @"RNPDFViewLinkPressNotification";
NSNotificationName const RNPDFViewSearchResultNotification = @"RNPDFViewSearchResultNotification";

-(instancetype) initWithFrame:(CGRect) frame {
    self = [super initWithFrame:frame];
    if (self) {
        // Links to URLs are reported to JavaScript instead of being opened by PDFKit.
        self.delegate = self;
        _selectable = YES;
        _focusedSearchMatch = -1;

        _scaleTracker = [RNPDFScaleTracker new];
        _scaleTracker.view = self;

        UIPinchGestureRecognizer *pinch = [[UIPinchGestureRecognizer alloc] initWithTarget:_scaleTracker action:@selector(wakeScaleTracking:)];
        pinch.cancelsTouchesInView = NO;
        pinch.delaysTouchesEnded = NO;
        pinch.delegate = _scaleTracker;
        [self addGestureRecognizer:pinch];

        UITapGestureRecognizer *doubleTap = [[UITapGestureRecognizer alloc] initWithTarget:_scaleTracker action:@selector(wakeScaleTracking:)];
        doubleTap.numberOfTapsRequired = 2;
        doubleTap.cancelsTouchesInView = NO;
        doubleTap.delaysTouchesEnded = NO;
        doubleTap.delegate = _scaleTracker;
        [self addGestureRecognizer:doubleTap];

        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(wakeScaleTracking:)
                                                  name:PDFViewScaleChangedNotification object:self];
    }
    return self;
}

-(void) didMoveToWindow {
    [super didMoveToWindow];
    [_scaleLink invalidate];
    _scaleLink = nil;
    if (self.window != nil) {
        _scaleLink = [CADisplayLink displayLinkWithTarget:_scaleTracker selector:@selector(onScaleFrame)];
        _scaleLink.paused = YES;
        [_scaleLink addToRunLoop:NSRunLoop.mainRunLoop forMode:NSRunLoopCommonModes];
    }
}

-(void) dealloc {
    [_scaleLink invalidate];
    [NSNotificationCenter.defaultCenter removeObserver:self name:PDFViewScaleChangedNotification object:self];
}

-(void) wakeScaleTracking:(id) sender {
    _stableFrames = 0;
    _scaleLink.paused = NO;
}

-(void) onScaleFrame {
    CGFloat before = _lastScale;
    [self dispatchScaleChange];
    _stableFrames = before == _lastScale ? _stableFrames + 1 : 0;
    if (_stableFrames > 15) {
        _scaleLink.paused = YES;
        [self dispatchScaleChange:YES];
    }
}

-(void) dispatchScaleChange {
    [self dispatchScaleChange:NO];
}

-(void) dispatchScaleChange:(BOOL) force {
    if (self.document != nil && (!_scaleReady || self.minScaleFactor <= 0)) {
        return;
    }
    
    CGFloat fit = self.scaleFactorForSizeToFit > 0 ? self.scaleFactorForSizeToFit : self.minScaleFactor;
    CGFloat maxScale = self.document == nil ? 1 : MAX(1, self.maxScaleFactor / self.minScaleFactor);
    CGFloat scale = self.document == nil ? 1 : MIN(MAX(self.scaleFactor / fit, 1), maxScale);
    CGFloat lastScale = _lastScale == 0 ? 1 : _lastScale;
    
    if (scale == lastScale || (!force && scale != 1 && scale != maxScale && ABS(scale - lastScale) < 0.01)) {
        return;
    }
    
    _lastScale = scale;
    
    [NSNotificationCenter.defaultCenter postNotificationName:RNPDFViewScaleChangeNotification object:self userInfo:@{
        @"scale": [NSNumber numberWithDouble:scale],
    }];
}

// Called by PDFKit for URL links only: links to pages of the document keep navigating on their own.
// Implementing it stops PDFKit from opening the URL. It fires after the double-tap wait (about 350 ms).
-(void) PDFViewWillClickOnLink:(PDFView*) sender withURL:(NSURL*) url {
    NSString *absoluteURL = url.absoluteString;
    if (absoluteURL.length == 0) {
        return;
    }
    [NSNotificationCenter.defaultCenter postNotificationName:RNPDFViewLinkPressNotification object:self userInfo:@{
        @"url": absoluteURL,
    }];
}

// A password-protected PDF opens as a non-nil PDFDocument with pages, but renders blank until unlocked.
// Only `isLocked` is checked: owner-password-only PDFs are encrypted but open and render normally.
+(BOOL) isRenderableDocument:(PDFDocument*) document {
    return document != nil && !document.isLocked && document.pageCount > 0;
}

-(void) failDocumentLoad:(NSUInteger) documentLoad reason:(NSString*) reason {
    _documentLoading = NO;
    _pendingSearch = nil;
    _loadingPageCount = 0;
    _waitingForDocumentLayout = NO;
    _initialPage = nil;
    _pendingScrollIndex = nil;
    _pendingScrollSource = nil;
    self.document = nil;
    [self dispatchScaleChange];
    dispatch_async(dispatch_get_main_queue(), ^{
        if (documentLoad != self->_documentLoad) {
            return;
        }
        [NSNotificationCenter.defaultCenter postNotificationName:RNPDFViewErrorNotification object:self userInfo:@{
            @"reason": reason,
        }];
    });
}

-(void) setParams:(NSDictionary*) params {
    _scaleReady = NO;
    NSString *source = [params objectForKey:@"source"];
    NSString *maxZoomString = [params objectForKey:@"maxZoom"];
    NSString *singlePageString = [params objectForKey:@"singlePage"];
    BOOL singlePage = singlePageString != nil ? [singlePageString boolValue] : NO;
    PDFDisplayMode displayMode = singlePage ? kPDFDisplaySinglePage : kPDFDisplaySinglePageContinuous;
    
    NSUInteger documentLoad = ++_documentLoad;
    _initialPage = nil;
    [self clearSearch];
    if (source.length == 0 || (_pendingScrollSource.length > 0 && ![_pendingScrollSource isEqualToString:source])) {
        _pendingScrollIndex = nil;
        _pendingScrollSource = nil;
    }
    _source = source ?: @"";
    if (_pendingScrollIndex != nil) {
        _pendingScrollSource = _source;
    }
    _waitingForDocumentLayout = _source.length > 0;
    _documentLoading = _waitingForDocumentLayout;

    if (_waitingForDocumentLayout) {
        float maxZoom = maxZoomString != nil ? [maxZoomString floatValue] : 0;
        
        if (![source hasPrefix:@"file://"]) {
            source = [NSString stringWithFormat:@"%@%@", @"file://", source];
        }
        
        NSURL *url = [NSURL URLWithString:source];
        PDFDocument *pdfDocument = [[PDFDocument alloc] initWithURL:url];
        NSString *password = [params objectForKey:@"password"];
        if (pdfDocument.isLocked && [password isKindOfClass:NSString.class] && password.length > 0) {
            [pdfDocument unlockWithPassword:password];
        }
        if (![RNPDFView isRenderableDocument:pdfDocument]) {
            [self failDocumentLoad:documentLoad reason:pdfDocument.isLocked ? @"password" : @"invalid"];
            return;
        }
        _loadingPageCount = pdfDocument.pageCount;
        NSInteger initialPageIndex = [[params objectForKey:@"initialPageIndex"] integerValue];
        PDFPage *initialPage = !singlePage && initialPageIndex > 0 && (NSUInteger)initialPageIndex < _loadingPageCount
            ? [pdfDocument pageAtIndex:initialPageIndex]
            : nil;
        
        self.autoScales = YES;
        self.displayDirection = kPDFDisplayDirectionVertical;
        self.displaysPageBreaks = YES;
        self.pageShadowsEnabled = NO;
        self.displayMode = displayMode;
        
        dispatch_async(dispatch_get_main_queue(), ^{
            if (documentLoad != self->_documentLoad) {
                return;
            }
            self.document = pdfDocument;
            self->_documentLoading = NO;
            [self applySelectable];
            self->_initialPage = initialPage;
            self->_initialPageMaxZoom = maxZoom;
            [self applyInitialPage];
            [self runPendingSearch];
        });
        
      dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT, 0), ^{
        // In certain scenarios, scaleFactorForSizeToFit may be 0.
        // This results in invalid calculations for the CoreGraphics API, affecting the PDF positioning.
        // Consequence: PDF displayed in the wrong position and zoom unavailable.
        // This is a temporary workaround to handle the production bug until a better approach is implemented.
        sleep(1);
        
        dispatch_async(dispatch_get_main_queue(), ^{
          if (documentLoad != self->_documentLoad) {
            return;
          }
          self.minScaleFactor = self.scaleFactorForSizeToFit == 0 ? 1 : self.scaleFactorForSizeToFit;
          if (maxZoom > 0) {
            self.maxScaleFactor = maxZoom * self.minScaleFactor;
          }
          self->_scaleReady = YES;
          [self applySelectable];
          [self dispatchScaleChange];
          [self setNeedsLayout];
          self->_waitingForDocumentLayout = NO;
          BOOL initialPageApplied = self->_initialPage == nil;
          self->_initialPage = nil;
          NSNumber *pendingScrollIndex = nil;
          if ([self->_pendingScrollSource isEqualToString:self->_source]) {
            pendingScrollIndex = self->_pendingScrollIndex;
            self->_pendingScrollIndex = nil;
            self->_pendingScrollSource = nil;
          }
          if (self.document != pdfDocument) {
            return;
          }
          [self layoutIfNeeded];
          if (pendingScrollIndex != nil) {
            [self scrollToIndex:pendingScrollIndex.integerValue];
          } else if (initialPage != nil && (!initialPageApplied || self.currentPage == initialPage)) {
            // Apply it if layout never allowed it; otherwise realign after the scale reset unless the user scrolled away.
            [self goToPageTop:initialPage];
          }
        });
      });
    } else {
        self.document = nil;
        self.displayMode = displayMode;
        [self dispatchScaleChange];
    }
}

-(void) layoutSubviews {
    [super layoutSubviews];
    [self applyInitialPage];
}

-(void) applyInitialPage {
    CGFloat fitScale = self.scaleFactorForSizeToFit;
    // Before PDFKit computes a fit scale the page lands in the wrong place, so keep it for the next layout pass.
    if (_initialPage == nil || CGRectIsEmpty(self.bounds) || fitScale <= 0) {
        return;
    }
    PDFPage *page = _initialPage;
    _initialPage = nil;
    self.minScaleFactor = fitScale;
    if (_initialPageMaxZoom > 0) {
        self.maxScaleFactor = _initialPageMaxZoom * fitScale;
    }
    [self goToPageTop:page];
}

-(void) scrollToIndex:(NSInteger) index {
    [self scrollToIndex:index source:_source ?: @""];
}

-(void) scrollToIndex:(NSInteger) index source:(NSString*) source {
    if (index < 0) {
        return;
    }
    if (![source isEqualToString:_source ?: @""]) {
        if (source.length > 0) {
            _pendingScrollIndex = @(index);
            _pendingScrollSource = source;
        }
        return;
    }
    if (self.displayMode == kPDFDisplaySinglePage) {
        return;
    }
    PDFDocument *document = self.document;
    NSUInteger pageCount = _waitingForDocumentLayout ? _loadingPageCount : document.pageCount;
    if (pageCount > 0 && (NSUInteger)index >= pageCount) {
        return;
    }
    if (pageCount == 0 || _waitingForDocumentLayout) {
        _pendingScrollIndex = @(index);
        _pendingScrollSource = source;
        return;
    }

    [self resetZoom];
    [self goToPageTop:[document pageAtIndex:index]];
}

-(void) resetZoom {
    CGFloat minScale = self.minScaleFactor;
    CGFloat fitScale = self.scaleFactorForSizeToFit;
    if (fitScale > 0 && fitScale != minScale) {
        CGFloat maxScale = self.maxScaleFactor;
        CGFloat zoomLimit = minScale > 0 ? MAX(1, maxScale / minScale) : 1;
        if (fitScale > maxScale) {
            self.maxScaleFactor = fitScale * zoomLimit;
            self.minScaleFactor = fitScale;
        } else {
            self.minScaleFactor = fitScale;
            self.maxScaleFactor = fitScale * zoomLimit;
        }
    }
    self.scaleFactor = self.minScaleFactor;
    [self dispatchScaleChange];
}

-(void) goToPageTop:(PDFPage*) page {
    CGRect pageBounds = [page boundsForBox:self.displayBox];
    CGRect bounds = [self convertRect:pageBounds fromPage:page];
    CGPoint top = [self convertPoint:CGPointMake(CGRectGetMinX(bounds), CGRectGetMinY(bounds)) toPage:page];
    [self goToDestination:[[PDFDestination alloc] initWithPage:page atPoint:top]];

    // goToDestination can leave the page top slightly below the view top, so finish the alignment on PDFKit's scroll view.
    CGFloat remainingOffset = CGRectGetMinY([self convertRect:pageBounds fromPage:page]) - CGRectGetMinY(self.bounds);
    if (remainingOffset > 1) {
        UIView *ancestor = self.documentView.superview;
        while (ancestor != nil && ancestor != self && ![ancestor isKindOfClass:UIScrollView.class]) {
            ancestor = ancestor.superview;
        }
        if ([ancestor isKindOfClass:UIScrollView.class]) {
            UIScrollView *scrollView = (UIScrollView*) ancestor;
            CGFloat maxOffsetY = MAX(0, scrollView.contentSize.height - scrollView.bounds.size.height + scrollView.adjustedContentInset.bottom);
            CGPoint offset = scrollView.contentOffset;
            offset.y = MIN(offset.y + remainingOffset, maxOffsetY);
            [scrollView setContentOffset:offset animated:NO];
        }
    }
}

-(void) setSelectable:(BOOL) selectable {
    _selectable = selectable;
    [self applySelectable];
}

// Text selection comes from the text interaction gestures PDFKit installs on its document view,
// started by a long press. Links, zoom and scrolling use other gestures, so they keep working.
-(void) applySelectable {
    for (UIGestureRecognizer *gesture in self.documentView.gestureRecognizers) {
        gesture.enabled = _selectable;
    }
    for (UIGestureRecognizer *gesture in self.gestureRecognizers) {
        if ([gesture isKindOfClass:UILongPressGestureRecognizer.class]) {
            gesture.enabled = _selectable;
        }
    }
    if (!_selectable) {
        [self clearSelection];
    }
}

#pragma mark - Search

-(void) search:(NSString*) query requestId:(NSInteger) requestId highlight:(BOOL) highlight {
    [self clearSearch];
    __weak RNPDFView *weakSelf = self;
    _pendingSearch = ^{
        [weakSelf startSearch:query requestId:requestId highlight:highlight];
    };
    if (!_documentLoading) {
        [self runPendingSearch];
    }
}

-(void) runPendingSearch {
    void (^search)(void) = _pendingSearch;
    _pendingSearch = nil;
    if (search != nil) {
        search();
    }
}

-(void) startSearch:(NSString*) query requestId:(NSInteger) requestId highlight:(BOOL) highlight {
    PDFDocument *document = self.document;
    if (document == nil) {
        [self postSearchResult:requestId matches:@[]];
        return;
    }

    __weak RNPDFView *weakSelf = self;
    _search = [[RNPDFSearch alloc] initWithDocument:document];
    [_search find:query completion:^(NSArray<PDFSelection*> *matches) {
        [weakSelf finishSearch:requestId matches:matches highlight:highlight];
    }];
}

-(void) finishSearch:(NSInteger) requestId matches:(NSArray<PDFSelection*>*) matches highlight:(BOOL) highlight {
    _search = nil;
    _searchMatches = matches;
    _searchHighlighted = highlight;
    [self updateSearchHighlights];
    [self postSearchResult:requestId matches:[RNPDFSearch describeMatches:matches inDocument:self.document]];
}

-(void) postSearchResult:(NSInteger) requestId matches:(NSArray<NSDictionary*>*) matches {
    [NSNotificationCenter.defaultCenter postNotificationName:RNPDFViewSearchResultNotification object:self userInfo:@{
        @"requestId": @(requestId),
        @"matches": matches,
    }];
}

-(void) focusSearchMatch:(NSInteger) index {
    if (index < 0 || (NSUInteger) index >= _searchMatches.count) {
        return;
    }

    _focusedSearchMatch = index;
    [self updateSearchHighlights];
    if (self.displayMode == kPDFDisplaySinglePage) {
        return;
    }
    [self resetZoom];
    [self goToSelection:_searchMatches[index]];
}

-(void) clearSearch {
    _pendingSearch = nil;
    [_search cancel];
    _search = nil;
    _searchMatches = nil;
    _searchHighlighted = NO;
    _focusedSearchMatch = -1;
    self.highlightedSelections = nil;
}

-(void) updateSearchHighlights {
    if (!_searchHighlighted) {
        self.highlightedSelections = nil;
        return;
    }

    UIColor *matchColor = [UIColor colorWithRed:1 green:0.84 blue:0 alpha:0.35];
    for (PDFSelection *selection in _searchMatches) {
        selection.color = matchColor;
    }
    NSMutableArray<PDFSelection*> *highlights = [_searchMatches mutableCopy];
    if (_focusedSearchMatch >= 0 && (NSUInteger) _focusedSearchMatch < _searchMatches.count) {
        // A new selection object: PDFKit does not redraw a highlight whose color changed.
        PDFSelection *focused = [_searchMatches[_focusedSearchMatch] copy];
        focused.color = [UIColor colorWithRed:1 green:0.47 blue:0 alpha:0.5];
        [highlights addObject:focused];
    }
    self.highlightedSelections = highlights;
}

-(void) setDistanceBetweenPages:(NSNumber*) distance {
    float marginBottom = distance != nil && self.displayMode == kPDFDisplaySinglePageContinuous
    ? [distance floatValue]
    : 0;
    
    self.pageBreakMargins = UIEdgeInsetsMake(0, 0, marginBottom, 0);
    
    [self setNeedsLayout];
}

@end
