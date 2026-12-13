package com.droid.ringcut.feature.result.models

import androidx.annotation.Keep

// Navigation finds this class by name, so R8 must not rename it.
@Keep
enum class ResultKind { RingtoneSet, NotSet, Saved }
