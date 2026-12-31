package com.iamsandeshk.calculator.engine

/** A problem the user can understand and fix. [incomplete] marks input that is merely unfinished. */
class CalcError(override val message: String, val incomplete: Boolean = false) : Exception(message)

internal fun fail(message: String): Nothing = throw CalcError(message)
internal fun unfinished(message: String): Nothing = throw CalcError(message, incomplete = true)
