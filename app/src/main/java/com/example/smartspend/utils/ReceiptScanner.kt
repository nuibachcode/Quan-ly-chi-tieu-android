package com.example.smartspend.utils

import android.content.Context
import android.net.Uri
import com.example.smartspend.domain.ReceiptParser
import com.example.smartspend.domain.ScannedReceiptResult
import com.example.smartspend.domain.TextFragment
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Đọc chữ trên ảnh hóa đơn bằng ML Kit (chạy trên thiết bị); việc phân tích do [ReceiptParser] đảm nhận. */
object ReceiptScanner {

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun scanFromUri(context: Context, uri: Uri): ScannedReceiptResult = withContext(Dispatchers.Default) {
        val visionText = recognizer.process(InputImage.fromFilePath(context, uri)).await()
        val fragments = visionText.textBlocks.flatMap { it.lines }.mapNotNull { line ->
            line.boundingBox?.let { box -> TextFragment(line.text, box.left, box.top, box.bottom) }
        }
        ReceiptParser.parse(ReceiptParser.mergeRows(fragments))
    }
}
