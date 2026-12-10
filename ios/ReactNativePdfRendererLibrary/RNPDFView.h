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

#import <Foundation/Foundation.h>
#import <UIKit/UIKit.h>
#import <PDFKit/PDFKit.h>

#ifdef RCT_NEW_ARCH_ENABLED
#else
#import <React/RCTComponent.h>
#endif

@interface RNPDFView: PDFView

#ifdef RCT_NEW_ARCH_ENABLED
#else
@property (nonatomic, copy) RCTBubblingEventBlock onRnPdfPageChange;
@property (nonatomic, copy) RCTBubblingEventBlock onRnPdfError;
@property (nonatomic, copy) RCTBubblingEventBlock onRnPdfScaleChange;
@property (nonatomic, copy) RCTBubblingEventBlock onRnPdfLinkPress;
@property (nonatomic, copy) RCTBubblingEventBlock onRnPdfSearchResult;
#endif

FOUNDATION_EXPORT NSNotificationName const RNPDFViewErrorNotification;
FOUNDATION_EXPORT NSNotificationName const RNPDFViewScaleChangeNotification;
FOUNDATION_EXPORT NSNotificationName const RNPDFViewLinkPressNotification;
FOUNDATION_EXPORT NSNotificationName const RNPDFViewSearchResultNotification;
-(void) setDistanceBetweenPages:(NSNumber*) distance;
-(void) setSelectable:(BOOL) selectable;
-(void) search:(NSString*) query requestId:(NSInteger) requestId highlight:(BOOL) highlight;
-(void) focusSearchMatch:(NSInteger) index;
-(void) clearSearch;
-(void) setParams:(NSDictionary*) params;
-(void) scrollToIndex:(NSInteger) index;
-(void) scrollToIndex:(NSInteger) index source:(NSString*) source;

@end
