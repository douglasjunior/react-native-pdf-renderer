//  MIT License
//
//  Copyright (c) 2025 Douglas Nassif Roma Junior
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

#import "RNPdfRendererComponentView.h"

#import <react/renderer/components/rnpdfrenderer_codegen/ComponentDescriptors.h>
#import <react/renderer/components/rnpdfrenderer_codegen/EventEmitters.h>
#import <react/renderer/components/rnpdfrenderer_codegen/Props.h>
#import <react/renderer/components/rnpdfrenderer_codegen/RCTComponentViewHelpers.h>

using namespace facebook::react;

@interface RNPdfRendererComponentView () <RCTRNPdfRendererViewViewProtocol>
@end

@implementation RNPdfRendererComponentView {
    RNPDFView * _pdfView;
}

- (instancetype)initWithFrame:(CGRect)frame
{
    if (self = [super initWithFrame:frame]) {
        static const auto defaultProps = std::make_shared<const RNPdfRendererViewProps>();
        _props = defaultProps;

        _pdfView = [RNPDFView new];
        _pdfView.backgroundColor = UIColor.clearColor;
        [self addSubview:_pdfView];

        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handlePageChange:) name:PDFViewPageChangedNotification object:_pdfView];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleError:) name:RNPDFViewErrorNotification object:_pdfView];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleScaleChange:) name:RNPDFViewScaleChangeNotification object:_pdfView];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleLinkPress:) name:RNPDFViewLinkPressNotification object:_pdfView];
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(handleSearchResult:) name:RNPDFViewSearchResultNotification object:_pdfView];
    }
    return self;
}

+(BOOL)shouldBeRecycled
{
    // We are disabling recycling for this native view to prevent it from being cached.
    // This ensures that the PDF is reloaded every time the component is re-mounted
    // or any of its props change, providing a fresh instance for each render.
    return NO;
}

- (void)dealloc
{
    [NSNotificationCenter.defaultCenter removeObserver:self];
}

- (void)handleScaleChange:(NSNotification*) notification {
    if (notification.object != _pdfView) {
        return;
    }
    
    RNPdfRendererViewEventEmitter::OnScaleChange result = RNPdfRendererViewEventEmitter::OnScaleChange{};
    result.scale = [notification.userInfo[@"scale"] floatValue];
    
    if (_eventEmitter) {
        self.eventEmitter.onScaleChange(result);
    }
}

- (void) handleLinkPress:(NSNotification*) notification {
    if (notification.object != _pdfView) {
        return;
    }

    RNPdfRendererViewEventEmitter::OnLinkPress result = RNPdfRendererViewEventEmitter::OnLinkPress{};
    result.url = std::string([notification.userInfo[@"url"] UTF8String] ?: "");

    if (_eventEmitter) {
        self.eventEmitter.onLinkPress(result);
    }
}

- (void) handleSearchResult:(NSNotification*) notification {
    if (notification.object != _pdfView || !_eventEmitter) {
        return;
    }

    RNPdfRendererViewEventEmitter::OnSearchResult result{};
    result.requestId = [notification.userInfo[@"requestId"] intValue];
    result.supported = true;
    for (NSDictionary *match in notification.userInfo[@"matches"]) {
        result.matches.push_back([self searchMatchFromDictionary:match]);
    }
    self.eventEmitter.onSearchResult(result);
}

- (RNPdfRendererViewEventEmitter::OnSearchResultMatches) searchMatchFromDictionary:(NSDictionary*) match {
    RNPdfRendererViewEventEmitter::OnSearchResultMatches result{};
    result.page = [match[@"page"] intValue];
    for (NSDictionary *rect in match[@"rects"]) {
        RNPdfRendererViewEventEmitter::OnSearchResultMatchesRects bounds{};
        bounds.x = [rect[@"x"] floatValue];
        bounds.y = [rect[@"y"] floatValue];
        bounds.width = [rect[@"width"] floatValue];
        bounds.height = [rect[@"height"] floatValue];
        result.rects.push_back(bounds);
    }
    return result;
}

- (void) handleError:(NSNotification*) notification {
    if (notification.object != _pdfView) {
        return;
    }
    
    RNPdfRendererViewEventEmitter::OnError result = RNPdfRendererViewEventEmitter::OnError{};
    result.reason = std::string([notification.userInfo[@"reason"] UTF8String] ?: "invalid");
    
    if (_eventEmitter) {
        self.eventEmitter.onError(result);
    }
}

- (void)handlePageChange:(NSNotification*) notification {
    if (notification.object != _pdfView) {
        return;
    }
    
    NSUInteger currentPageNumber = [_pdfView.document indexForPage:_pdfView.currentPage];
    
    RNPdfRendererViewEventEmitter::OnPageChange result = RNPdfRendererViewEventEmitter::OnPageChange{};
    result.position = currentPageNumber;
    result.total = _pdfView.document.pageCount;
    
    if (_eventEmitter) {
        self.eventEmitter.onPageChange(result);
    }
}

- (void)updateProps:(Props::Shared const &)props oldProps:(Props::Shared const &)oldProps
{
    const auto &oldViewProps = *std::static_pointer_cast<RNPdfRendererViewProps const>(_props);
    const auto &newViewProps = *std::static_pointer_cast<RNPdfRendererViewProps const>(props);
    
    if (oldViewProps.params.source != newViewProps.params.source ||
        oldViewProps.params.maxZoom != newViewProps.params.maxZoom ||
        oldViewProps.params.singlePage != newViewProps.params.singlePage ||
        oldViewProps.params.password != newViewProps.params.password) {
        
        NSString *sourceString = [NSString stringWithUTF8String:newViewProps.params.source.c_str()];
        NSString *passwordString = [NSString stringWithUTF8String:newViewProps.params.password.c_str()] ?: @"";
        
        NSDictionary* params = @{
            @"source": sourceString,
            @"initialPageIndex": @(newViewProps.params.initialPageIndex),
            @"maxZoom": @(newViewProps.params.maxZoom),
            @"singlePage": @(newViewProps.params.singlePage),
            @"password": passwordString
        };
        
        [_pdfView setParams: params];
        
        [self setNeedsLayout];
    }
    
    if (oldViewProps.selectable != newViewProps.selectable) {
        [_pdfView setSelectable:newViewProps.selectable];
    }
    
    if (oldViewProps.distanceBetweenPages != newViewProps.distanceBetweenPages) {
        [_pdfView setDistanceBetweenPages: @(newViewProps.distanceBetweenPages)];
    }
    
    [super updateProps:props oldProps:oldProps];
}

-(void)layoutSubviews
{
    [super layoutSubviews];
    _pdfView.frame = self.bounds;
}

- (void)scrollToIndex:(NSInteger)index source:(NSString *)source
{
    [_pdfView scrollToIndex:index source:source];
}

- (void)search:(NSInteger)requestId query:(NSString *)query highlight:(BOOL)highlight
{
    [_pdfView search:query requestId:requestId highlight:highlight];
}

- (void)focusSearchMatch:(NSInteger)index
{
    [_pdfView focusSearchMatch:index];
}

- (void)clearSearch
{
    [_pdfView clearSearch];
}

- (void)handleCommand:(const NSString *)commandName args:(const NSArray *)args
{
    RCTRNPdfRendererViewHandleCommand(self, commandName, args);
}

// Event emitter convenience method
- (const RNPdfRendererViewEventEmitter &)eventEmitter
{
    return static_cast<const RNPdfRendererViewEventEmitter &>(*_eventEmitter);
}

+ (ComponentDescriptorProvider)componentDescriptorProvider
{
    return concreteComponentDescriptorProvider<RNPdfRendererViewComponentDescriptor>();
}

@end

#endif // RCT_NEW_ARCH_ENABLED
