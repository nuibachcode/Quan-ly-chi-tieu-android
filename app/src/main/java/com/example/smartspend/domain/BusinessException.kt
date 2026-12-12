package com.example.smartspend.domain

/** Lỗi nghiệp vụ có thông điệp hiển thị trực tiếp được cho người dùng. */
class BusinessException(message: String) : Exception(message)
