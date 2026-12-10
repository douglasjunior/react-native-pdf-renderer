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

package com.github.douglasjunior.reactNativePdfRenderer.modules.content;

import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.os.ext.SdkExtensions;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;

/**
 * An open document, backed by the best renderer available on the device. Like the platform
 * renderers, it allows one open page at a time, so callers must serialize access.
 */
public abstract class PdfSession implements Closeable {
    private final ParcelFileDescriptor mFileDescriptor;

    PdfSession(ParcelFileDescriptor fileDescriptor) {
        mFileDescriptor = fileDescriptor;
    }

    /**
     * @param password used only when the document requires one and the device supports it
     * @throws SecurityException when the document requires a password that is missing, wrong
     *                           or not supported on this device
     * @throws IOException       when the file cannot be read or is not a valid PDF
     */
    @NonNull
    public static PdfSession open(@NonNull File file, @Nullable String password) throws IOException {
        try {
            return create(file, null);
        } catch (SecurityException e) {
            if (TextUtils.isEmpty(password) || !PdfSupport.isContentAvailable()) {
                throw e;
            }
            return create(file, password);
        }
    }

    @NonNull
    private static PdfSession create(File file, @Nullable String password) throws IOException {
        ParcelFileDescriptor fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
                    && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= PdfSupport.S_EXT_PDF_CONTENT) {
                return new PlatformPdfSession(fileDescriptor, password);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= PdfSupport.S_EXT_PDF_CONTENT) {
                return new PreVPdfSession(fileDescriptor, password);
            }
            return new LegacyPdfSession(fileDescriptor);
        } catch (IOException | RuntimeException e) {
            closeQuietly(fileDescriptor);
            throw e;
        }
    }

    public abstract int getPageCount();

    @NonNull
    public abstract PdfPage openPage(int index);

    abstract void closeRenderer();

    @Override
    public void close() {
        closeRenderer();
        closeQuietly(mFileDescriptor);
    }

    private static void closeQuietly(ParcelFileDescriptor fileDescriptor) {
        try {
            fileDescriptor.close();
        } catch (IOException ignored) {
        }
    }
}
