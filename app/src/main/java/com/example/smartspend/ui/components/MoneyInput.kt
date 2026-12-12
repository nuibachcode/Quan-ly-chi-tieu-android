package com.example.smartspend.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.data.local.entity.WalletEntity
import com.example.smartspend.utils.Formatters

/** Tối đa 12 chữ số (999 tỷ), đủ dùng cho cá nhân và vẫn chính xác tuyệt đối với kiểu Double. */
const val MAX_MONEY_DIGITS = 12

/** Trả về chuỗi số hợp lệ, hoặc null nếu phải bỏ qua thao tác nhập. */
fun sanitizeMoneyInput(input: String): String? {
    val digits = input.filter { it in '0'..'9' }.trimStart('0')
    return digits.takeIf { it.length <= MAX_MONEY_DIGITS }
}

/** Cộng nhanh một khoản vào số đang nhập; giữ nguyên nếu vượt giới hạn. */
fun addToMoneyInput(current: String, amount: Long): String =
    sanitizeMoneyInput(((current.toLongOrNull() ?: 0L) + amount).toString()) ?: current

/** Ô nhập tiền: giá trị lưu là chuỗi số thuần, chỉ phần hiển thị có dấu phân cách hàng nghìn. */
@Composable
fun MoneyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "0",
    textStyle: TextStyle = LocalTextStyle.current,
    placeholderStyle: TextStyle = LocalTextStyle.current,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors()
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> sanitizeMoneyInput(input)?.let(onValueChange) },
        label = label?.let { { Text(it) } },
        placeholder = { Text(placeholder, style = placeholderStyle) },
        textStyle = textStyle,
        singleLine = true,
        visualTransformation = ThousandsTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = colors,
        modifier = modifier.fillMaxWidth()
    )
}

/** Hiển thị 1250000 thành 1,250,000 mà không làm lệch vị trí con trỏ. */
object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val formatted = raw.reversed().chunked(3).joinToString(",").reversed()
        return TransformedText(AnnotatedString(formatted), object : OffsetMapping {
            // Số dấu phẩy đứng trước vị trí offset của chuỗi gốc
            private fun separatorsBefore(offset: Int): Int =
                (1 until offset + 1).count { index -> index < raw.length && (raw.length - index) % 3 == 0 }

            override fun originalToTransformed(offset: Int): Int = offset + separatorsBefore(offset)

            override fun transformedToOriginal(offset: Int): Int =
                offset - formatted.take(offset).count { it == ',' }
        })
    }
}

/** Chọn ví bằng chip. Nếu có [noneLabel] thì cho phép không chọn ví nào (giá trị null). */
@Composable
fun WalletPicker(
    title: String,
    wallets: List<WalletEntity>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    noneLabel: String? = null
) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (noneLabel != null) {
                item {
                    FilterChip(
                        selected = selectedId == null,
                        onClick = { onSelect(null) },
                        label = { Text(noneLabel, fontSize = 12.sp) }
                    )
                }
            }
            items(wallets, key = { it.id }) { wallet ->
                FilterChip(
                    selected = selectedId == wallet.id,
                    onClick = { onSelect(wallet.id) },
                    label = { Text("${wallet.name} (${Formatters.moneyWithUnit(wallet.balance)})", fontSize = 12.sp) }
                )
            }
        }
    }
}
