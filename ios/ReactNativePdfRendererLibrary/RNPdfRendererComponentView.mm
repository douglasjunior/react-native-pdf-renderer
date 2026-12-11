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

#import "RNPdfRendererComponentView.h"
#import "RNPDFView.h"

#import <react/renderer/components/rnpdfrenderer_codegen/ComponentDescriptors.h>
#import <react/renderer/components/rnpdfrenderer_codegen/EventEmitters.h>
#import <react/renderer/components/rnpdfrenderer_codegen/Props.h>
#import <react/renderer/components/rnpdfrenderer_codegen/RCTComponentViewHelpers.h>

#include <cmath>
#include <string>

using namespace facebook::react;

static void AppendJsonNumber(std::string &json, CGFloat value)
{
    char buffer[32];
    snprintf(buffer, sizeof(buffer), ",%g", std::isfinite(value) ? static_cast<double>(value) : 0.0);
    json += buffer;
}

/// One array per match: [page, x, y, width, height, ...], four numbers per line. A single
/// string is much cheaper to send than one JavaScript object per match and per rectangle.
static std::string MatchesJson(NSArray<RNPDFSearchMatch *> *matches)
{
    std::string json;
    json.reserve(matches.count * 40);
    json += '[';
    BOOL first = YES;
    for (RNPDFSearchMatch *match in matches) {
        json += first ? "[" : ",[";
        first = NO;
        json += std::to_string(match.pageIndex);
        for (NSValue *value in match.rects) {
            CGRect rect = value.CGRectValue;
            AppendJsonNumber(json, rect.origin.x);
            AppendJsonNumber(json, rect.origin.y);
            AppendJsonNumber(json, rect.size.width);
            AppendJsonNumber(json, rect.size.height);
        }
        json += ']';
    }
    json += ']';
    return json;
}

@interface RNPdfRendererComponentView () <RCTRNPdfRendererViewViewProtocol, RNPDFViewEventDelegate>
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
        _pdfView.eventDelegate = self;
        [self addSubview:_pdfView];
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

#pragma mark - RNPDFViewEventDelegate

- (void)pdfView:(RNPDFView *)view didChangePage:(NSUInteger)pageIndex total:(NSUInteger)total
{
    if (!_eventEmitter) {
        return;
    }
    self.eventEmitter.onPageChange({
        .position = static_cast<int>(pageIndex),
        .total = static_cast<int>(total),
    });
}

- (void)pdfView:(RNPDFView *)view didChangeScale:(CGFloat)scale
{
    if (!_eventEmitter) {
        return;
    }
    self.eventEmitter.onScaleChange({ .scale = static_cast<Float>(scale) });
}

- (void)pdfView:(RNPDFView *)view didFailWithReason:(NSString *)reason
{
    if (!_eventEmitter) {
        return;
    }
    self.eventEmitter.onError({ .reason = std::string(reason.UTF8String) });
}

- (void)pdfView:(RNPDFView *)view didPressLink:(NSString *)url
{
    if (!_eventEmitter) {
        return;
    }
    self.eventEmitter.onLinkPress({ .url = std::string(url.UTF8String) });
}

- (void)pdfView:(RNPDFView *)view
    didFinishSearch:(NSInteger)requestId
             status:(RNPDFSearchStatus)status
            matches:(NSArray<RNPDFSearchMatch *> *)matches
{
    if (!_eventEmitter) {
        return;
    }

    RNPdfRendererViewEventEmitter::OnSearchResult result{};
    result.requestId = static_cast<int>(requestId);
    result.status = status == RNPDFSearchStatusFound ? "found" : "cancelled";
    result.matches = MatchesJson(matches);
    self.eventEmitter.onSearchResult(result);
}

#pragma mark - Props and commands

- (void)updateProps:(Props::Shared const &)props oldProps:(Props::Shared const &)oldProps
{
    const auto &oldViewProps = *std::static_pointer_cast<RNPdfRendererViewProps const>(_props);
    const auto &newViewProps = *std::static_pointer_cast<RNPdfRendererViewProps const>(props);
    
    const auto &oldParams = oldViewProps.params;
    const auto &newParams = newViewProps.params;
    if (oldParams.source != newParams.source ||
        oldParams.maxZoom != newParams.maxZoom ||
        oldParams.singlePage != newParams.singlePage ||
        oldParams.password != newParams.password) {
        [_pdfView loadSource:[NSString stringWithUTF8String:newParams.source.c_str()]
                    password:[NSString stringWithUTF8String:newParams.password.c_str()]
            initialPageIndex:newParams.initialPageIndex
                  singlePage:newParams.singlePage
                     maxZoom:newParams.maxZoom];
        [self setNeedsLayout];
    }

    if (oldViewProps.selectable != newViewProps.selectable) {
        [_pdfView setSelectable:newViewProps.selectable];
    }
    
    if (oldViewProps.distanceBetweenPages != newViewProps.distanceBetweenPages) {
        [_pdfView setDistanceBetweenPages:newViewProps.distanceBetweenPages];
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

- (void)search:(NSInteger)requestId
          query:(NSString *)query
      highlight:(BOOL)highlight
     maxResults:(NSInteger)maxResults
         source:(NSString *)source
{
    [_pdfView search:query requestId:requestId highlight:highlight maxResults:MAX(maxResults, 0) source:source];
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

