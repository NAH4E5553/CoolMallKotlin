package com.joker.coolmall.core.model.request

import kotlinx.serialization.Serializable

/** Partial profile update sent after uploading the cropped photo. */
@Serializable
data class UpdateAvatarRequest(val avatarUrl: String)
