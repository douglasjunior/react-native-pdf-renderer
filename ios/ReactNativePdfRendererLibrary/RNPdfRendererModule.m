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

#ifdef RCT_NEW_ARCH_ENABLED
#else

#import "RNPdfRendererModule.h"
#import <React/RCTBridge.h>
#import <React/RCTConvert.h>
#import <React/RCTUIManager.h>

@implementation RNPdfRendererModule

RCT_EXPORT_MODULE(RNPdfRendererView)

BOOL observerAdded = NO;

- (UIView *)view
{
    if (!observerAdded) {
        observerAdded = YES;
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handlePageChange:) name:PDFViewPageChangedNotification object:nil];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleError:) name:RNPDFViewErrorNotification object:nil];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleScaleChange:) name:RNPDFViewScaleChangeNotification object:nil];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleLinkPress:) name:RNPDFViewLinkPressNotification object:nil];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleSearchResult:) name:RNPDFViewSearchResultNotification object:nil];
    }
    
    RNPDFView *view = [[RNPDFView alloc] init];
    
    return view;
}

- (void)dealloc
{
    if (observerAdded) {
        observerAdded = NO;
        [NSNotificationCenter.defaultCenter removeObserver:self];
    }
}

- (void) handleError:(NSNotification*) notification {
    if ([RNPDFView class] != [notification.object class]) {
        return;
    }
    
    RNPDFView *view = notification.object;
    NSString *reason = notification.userInfo[@"reason"] ?: @"invalid";
    
    dispatch_async(dispatch_get_main_queue(), ^{
        view.onRnPdfError(@{ @"reason": reason });
    });
}

- (void)handlePageChange:(NSNotification*) notification {
    if ([RNPDFView class] != [notification.object class]) {
        return;
    }
    
    RNPDFView *view = notification.object;
    
    NSUInteger currentPageNumber = [view.document indexForPage:view.currentPage];
    
    dispatch_async(dispatch_get_main_queue(), ^{
        view.onRnPdfPageChange(@{
            @"position": [NSNumber numberWithInteger:currentPageNumber],
            @"total":  [NSNumber numberWithInteger:view.document.pageCount],
        });
    });
}

- (void)handleLinkPress:(NSNotification*) notification {
    if ([RNPDFView class] != [notification.object class]) {
        return;
    }

    RNPDFView *view = notification.object;
    NSString *url = notification.userInfo[@"url"];

    dispatch_async(dispatch_get_main_queue(), ^{
        if (view.onRnPdfLinkPress) {
            view.onRnPdfLinkPress(@{ @"url": url });
        }
    });
}

- (void)handleSearchResult:(NSNotification*) notification {
    if ([RNPDFView class] != [notification.object class]) {
        return;
    }

    RNPDFView *view = notification.object;
    NSDictionary *userInfo = notification.userInfo;

    dispatch_async(dispatch_get_main_queue(), ^{
        if (view.onRnPdfSearchResult) {
            view.onRnPdfSearchResult(@{
                @"requestId": userInfo[@"requestId"],
                @"supported": @YES,
                @"matches": userInfo[@"matches"],
            });
        }
    });
}

- (void)handleScaleChange:(NSNotification*) notification {
    if ([RNPDFView class] != [notification.object class]) {
        return;
    }
    
    RNPDFView *view = notification.object;
    NSNumber *scale = notification.userInfo[@"scale"];
    
    dispatch_async(dispatch_get_main_queue(), ^{
        view.onRnPdfScaleChange(@{
            @"scale": scale,
        });
    });
}

- (void)withPdfView:(NSNumber *)reactTag run:(void (^)(RNPDFView *view))block
{
    [self.bridge.uiManager addUIBlock:^(__unused RCTUIManager *uiManager, NSDictionary<NSNumber *, UIView *> *viewRegistry) {
        UIView *view = viewRegistry[reactTag];
        if ([view isKindOfClass:RNPDFView.class]) {
            block((RNPDFView *)view);
        }
    }];
}

RCT_EXPORT_VIEW_PROPERTY(onRnPdfPageChange, RCTBubblingEventBlock)
RCT_EXPORT_VIEW_PROPERTY(onRnPdfError, RCTBubblingEventBlock)
RCT_EXPORT_VIEW_PROPERTY(onRnPdfScaleChange, RCTBubblingEventBlock)
RCT_EXPORT_VIEW_PROPERTY(onRnPdfLinkPress, RCTBubblingEventBlock)
RCT_EXPORT_VIEW_PROPERTY(onRnPdfSearchResult, RCTBubblingEventBlock)

RCT_EXPORT_METHOD(scrollToIndex:(nonnull NSNumber *)reactTag index:(NSInteger)index source:(NSString *)source)
{
    [self withPdfView:reactTag run:^(RNPDFView *view) {
        [view scrollToIndex:index source:source];
    }];
}

RCT_EXPORT_METHOD(search:(nonnull NSNumber *)reactTag requestId:(NSInteger)requestId query:(NSString *)query highlight:(BOOL)highlight)
{
    [self withPdfView:reactTag run:^(RNPDFView *view) {
        [view search:query requestId:requestId highlight:highlight];
    }];
}

RCT_EXPORT_METHOD(focusSearchMatch:(nonnull NSNumber *)reactTag index:(NSInteger)index)
{
    [self withPdfView:reactTag run:^(RNPDFView *view) {
        [view focusSearchMatch:index];
    }];
}

RCT_EXPORT_METHOD(clearSearch:(nonnull NSNumber *)reactTag)
{
    [self withPdfView:reactTag run:^(RNPDFView *view) {
        [view clearSearch];
    }];
}

RCT_CUSTOM_VIEW_PROPERTY(params, NSDictionary, RNPDFView)
{
    [view setParams:json];
}

RCT_CUSTOM_VIEW_PROPERTY(selectable, BOOL, RNPDFView)
{
    [view setSelectable:json == nil ? YES : [RCTConvert BOOL:json]];
}

RCT_CUSTOM_VIEW_PROPERTY(distanceBetweenPages, NSNumber, RNPDFView)
{
    [view setDistanceBetweenPages:json];
}

@end

#endif // RCT_NEW_ARCH_ENABLED
