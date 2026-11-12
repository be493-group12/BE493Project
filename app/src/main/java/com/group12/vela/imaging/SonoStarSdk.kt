package com.group12.vela.imaging

import androidx.fragment.app.Fragment
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy

/**
 * Bridge to the SonoStar / Sonoptek Android SDK ("wirelessusgkit", the library the vendor's
 * WirelessUSDemo app uses).
 *
 * WHY REFLECTION? The SDK is a private .aar that is not part of this project's source. Looking
 * its classes up by name at run time means:
 *   - the app still builds and runs (with the simulated probe) before the .aar is copied in;
 *   - Developer options can list and call ANYTHING the SDK exposes, not only what we wrapped.
 *
 * The names used here come straight from the vendor demo's MainActivity.java:
 *
 *   USSetting.registerCallback(USCallback)      USSetting.toggleLive()
 *   USSetting.showUSButton(boolean)             USSetting.visibleInformation(boolean)
 *   USSetting.setGain(30..105) / getGain()      USSetting.setDepth(0..3) / getDepth() -> mm
 *   USSetting.setDR(40..110) / getDR()          USSetting.setEnhanceLevel(0..4) / get...
 *   USSetting.setFocus(0..3) / getFocus()       USSetting.setHarmonic(boolean) / getHarmonic()
 *   USSetting.setUSMode(USSetting.USMode.B)     USSetting.selectExamination(USSetting.LINE_EXAM_...)
 *   USUtil.getProbeType()                       USUtil.getProbePassWord(ssid)
 *   new USFragment()   <- the SDK's own screen; it owns the connection to the probe
 *
 * Once the .aar is in app/libs you can also call the SDK directly, exactly like the demo does:
 *
 *   import com.sonoptek.wirelessusgkit.open.USSetting
 *   USSetting.setGain(80)
 *
 * and that is a fine thing to do in new code. This object exists so nothing breaks without it.
 */
object SonoStarSdk {
    const val SETTING_CLASS = "com.sonoptek.wirelessusgkit.open.USSetting"
    const val UTIL_CLASS = "com.sonoptek.wirelessusgkit.open.USUtil"
    const val CALLBACK_CLASS = "com.sonoptek.wirelessusgkit.open.USCallback"
    const val FRAGMENT_CLASS = "com.sonoptek.wirelessusgkit.view.USFragment"

    /** Outcome of a reflective call: [ok] with a [value], or not ok with an [error] message. */
    class CallResult(val ok: Boolean, val value: Any?, val error: String?) {
        override fun toString(): String = if (ok) "OK -> $value" else "FAILED: $error"
    }

    /** One public static method or field of an SDK class, for the SDK explorer. */
    class ApiMember(
        val owner: String,
        val name: String,
        val isField: Boolean,
        /** Readable signature, e.g. "setGain(int): void" or "LINE_EXAM_CAROTID = 3". */
        val signature: String,
        val parameterTypes: List<Class<*>>,
        /** The method itself, so the explorer calls exactly this overload. Null for fields. */
        val method: Method? = null,
    ) {
        /** What may be typed for parameter [index]: the type name, plus the choices for an enum. */
        fun parameterHint(index: Int): String {
            val type = parameterTypes[index]
            val constants = if (type.isEnum) type.enumConstants else null
            return if (constants != null && constants.isNotEmpty()) {
                type.simpleName + ": " + constants.joinToString(" | ") { (it as Enum<*>).name }
            } else {
                type.simpleName
            }
        }
    }

    private fun find(name: String): Class<*>? = try {
        // initialize = false: only check the class is packaged; do not run its static code yet.
        Class.forName(name, false, SonoStarSdk::class.java.classLoader)
    } catch (t: Throwable) {
        null
    }

    val settingClass: Class<*>? by lazy { find(SETTING_CLASS) }
    val utilClass: Class<*>? by lazy { find(UTIL_CLASS) }
    val callbackClass: Class<*>? by lazy { find(CALLBACK_CLASS) }
    val fragmentClass: Class<*>? by lazy { find(FRAGMENT_CLASS) }

    /** True when the SDK library is packaged in the app. */
    val isPresent: Boolean
        get() = settingClass != null && callbackClass != null && fragmentClass != null

    /** Names of the SDK classes that could not be found (empty when everything is there). */
    fun missingClasses(): List<String> {
        val missing = ArrayList<String>()
        if (settingClass == null) missing += SETTING_CLASS
        if (utilClass == null) missing += UTIL_CLASS
        if (callbackClass == null) missing += CALLBACK_CLASS
        if (fragmentClass == null) missing += FRAGMENT_CLASS
        return missing
    }

    // ------------------------------------------------------------------ calling methods

    /** USSetting.[name]([args]). */
    fun callSetting(name: String, vararg args: Any?): CallResult = callStatic(settingClass, name, args)

    /** USUtil.[name]([args]). */
    fun callUtil(name: String, vararg args: Any?): CallResult = callStatic(utilClass, name, args)

    /**
     * Call a public static method by name. Arguments are converted to whatever the method
     * declares (so an Int works for an int, float or long parameter, and a String such as "B"
     * works for an enum parameter).
     */
    fun callStatic(owner: Class<*>?, name: String, args: Array<out Any?>): CallResult {
        if (owner == null) return CallResult(false, null, "SDK class not found (is the .aar in app/libs?)")
        val candidates = try {
            owner.methods.filter {
                it.name == name && Modifier.isStatic(it.modifiers) && it.parameterTypes.size == args.size
            }
        } catch (t: Throwable) {
            return CallResult(false, null, describe(t))
        }
        if (candidates.isEmpty()) {
            return CallResult(false, null, "${owner.simpleName} has no static method $name with ${args.size} argument(s)")
        }
        var lastError: String? = null
        for (method in candidates) {
            val converted = convertArguments(method.parameterTypes, args) ?: continue
            try {
                return CallResult(true, method.invoke(null, *converted), null)
            } catch (e: InvocationTargetException) {
                lastError = describe(e.targetException ?: e)
            } catch (t: Throwable) {
                lastError = describe(t)
            }
        }
        return CallResult(false, null, lastError ?: "arguments do not fit ${owner.simpleName}.$name")
    }

    /**
     * Call exactly the method [member] describes, with arguments typed as text (what the SDK
     * explorer in Developer options does). "80" becomes an int, "true" a boolean, "B" an enum.
     */
    fun invoke(member: ApiMember, textArguments: List<String>): CallResult {
        val method = member.method ?: return CallResult(false, null, "${member.name} is a constant, not a method")
        if (textArguments.size != method.parameterTypes.size) {
            return CallResult(false, null, "${member.name} needs ${method.parameterTypes.size} argument(s)")
        }
        // Typing the word null passes a real null (only possible for object parameters).
        val raw = arrayOfNulls<Any?>(textArguments.size)
        for (i in textArguments.indices) {
            raw[i] = if (textArguments[i].trim() == "null") null else textArguments[i]
        }
        val converted = convertArguments(method.parameterTypes, raw)
            ?: return CallResult(false, null, "Could not read the arguments as (${member.parameterTypes.joinToString { it.simpleName }})")
        return try {
            CallResult(true, method.invoke(null, *converted), null)
        } catch (e: InvocationTargetException) {
            CallResult(false, null, describe(e.targetException ?: e))
        } catch (t: Throwable) {
            CallResult(false, null, describe(t))
        }
    }

    private fun describe(t: Throwable): String = "${t.javaClass.simpleName}: ${t.message ?: "(no message)"}"

    private fun convertArguments(types: Array<Class<*>>, args: Array<out Any?>): Array<Any?>? {
        val out = arrayOfNulls<Any?>(args.size)
        for (i in args.indices) {
            val converted = convertArgument(types[i], args[i]) ?: return null
            out[i] = converted.value
        }
        return out
    }

    private class Converted(val value: Any?)

    /** Convert [value] to parameter type [type]; null when that is not possible. */
    private fun convertArgument(type: Class<*>, value: Any?): Converted? {
        if (value == null) return if (type.isPrimitive) null else Converted(null)
        val text = value.toString().trim()
        return when (type) {
            Int::class.javaPrimitiveType, Int::class.javaObjectType ->
                number(value, text)?.let { Converted(it.toInt()) }
            Long::class.javaPrimitiveType, Long::class.javaObjectType ->
                number(value, text)?.let { Converted(it.toLong()) }
            Float::class.javaPrimitiveType, Float::class.javaObjectType ->
                number(value, text)?.let { Converted(it.toFloat()) }
            Double::class.javaPrimitiveType, Double::class.javaObjectType ->
                number(value, text)?.let { Converted(it.toDouble()) }
            Short::class.javaPrimitiveType, Short::class.javaObjectType ->
                number(value, text)?.let { Converted(it.toInt().toShort()) }
            Byte::class.javaPrimitiveType, Byte::class.javaObjectType ->
                number(value, text)?.let { Converted(it.toInt().toByte()) }
            Boolean::class.javaPrimitiveType, Boolean::class.javaObjectType -> when {
                value is Boolean -> Converted(value)
                text.equals("true", ignoreCase = true) -> Converted(true)
                text.equals("false", ignoreCase = true) -> Converted(false)
                else -> null
            }
            String::class.java -> Converted(text)
            else -> when {
                type.isInstance(value) -> Converted(value)
                type.isEnum -> type.enumConstants
                    ?.firstOrNull { (it as Enum<*>).name.equals(text, ignoreCase = true) }
                    ?.let { Converted(it) }
                else -> null
            }
        }
    }

    private fun number(value: Any, text: String): Number? =
        if (value is Number) value else text.toDoubleOrNull()

    // ------------------------------------------------------------------ constants and enums

    /** All public static fields of [owner] as name -> value (e.g. the LINE_EXAM_... presets). */
    fun staticFields(owner: Class<*>?): List<Pair<String, Any?>> {
        if (owner == null) return emptyList()
        return try {
            owner.fields
                .filter { Modifier.isStatic(it.modifiers) }
                .map { field ->
                    val value = try {
                        field.get(null)
                    } catch (t: Throwable) {
                        null
                    }
                    Pair(field.name, value)
                }
                .sortedBy { it.first }
        } catch (t: Throwable) {
            emptyList()
        }
    }

    /** The exam presets the SDK offers: every USSetting constant with "EXAM" in its name. */
    fun examPresets(): List<Pair<String, Any?>> =
        staticFields(settingClass).filter { it.first.contains("EXAM", ignoreCase = true) }

    /** Names of the imaging modes in USSetting.USMode (B, BM, Color, PDI, PW). */
    fun modeNames(): List<String> {
        val modeClass = find("$SETTING_CLASS\$USMode") ?: return emptyList()
        return try {
            modeClass.enumConstants?.map { (it as Enum<*>).name } ?: emptyList()
        } catch (t: Throwable) {
            emptyList()
        }
    }

    /** Public static methods and fields of USSetting and USUtil, for the SDK explorer. */
    fun describeApi(): List<ApiMember> {
        val members = ArrayList<ApiMember>()
        for (owner in listOfNotNull(settingClass, utilClass)) {
            try {
                for (m in owner.methods) {
                    if (!Modifier.isStatic(m.modifiers)) continue
                    if (m.declaringClass == Any::class.java) continue
                    val params = m.parameterTypes.joinToString(", ") { it.simpleName }
                    members += ApiMember(
                        owner = owner.simpleName,
                        name = m.name,
                        isField = false,
                        signature = "${m.name}($params): ${m.returnType.simpleName}",
                        parameterTypes = m.parameterTypes.toList(),
                        method = m,
                    )
                }
                for ((name, value) in staticFields(owner)) {
                    members += ApiMember(owner.simpleName, name, true, "$name = $value", emptyList())
                }
            } catch (t: Throwable) {
                // A class that fails to load is simply left out of the list.
            }
        }
        return members.sortedWith(compareBy({ it.owner }, { it.isField }, { it.name }))
    }

    // ------------------------------------------------------------------ fragment and callback

    /** A new instance of the SDK's screen (USFragment), or null if it cannot be created. */
    fun newFragment(): Fragment? = try {
        fragmentClass?.getDeclaredConstructor()?.newInstance() as? Fragment
    } catch (t: Throwable) {
        null
    }

    /**
     * USSetting.registerCallback(...) with an object that forwards every USCallback method to
     * [listener] as (method name, arguments). USCallback is an interface, so java.lang.reflect.Proxy
     * can implement it for us without the SDK being present at compile time.
     */
    fun registerCallback(listener: (method: String, args: Array<out Any?>) -> Unit): CallResult {
        val callback = callbackClass ?: return CallResult(false, null, "USCallback class not found")
        if (!callback.isInterface) return CallResult(false, null, "USCallback is not an interface in this SDK version")
        val handler = InvocationHandler { proxy, method, args ->
            when (method.name) {
                "toString" -> "VelaUSCallback"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.getOrNull(0)
                else -> {
                    try {
                        listener(method.name, args ?: emptyArray<Any?>())
                    } catch (t: Throwable) {
                        // Never let our own code crash the SDK's thread.
                    }
                    defaultReturn(method.returnType)
                }
            }
        }
        val proxy = try {
            Proxy.newProxyInstance(callback.classLoader, arrayOf(callback), handler)
        } catch (t: Throwable) {
            return CallResult(false, null, describe(t))
        }
        return callSetting("registerCallback", proxy)
    }

    /** What a callback method must return when we have nothing to say. */
    private fun defaultReturn(type: Class<*>): Any? = when (type) {
        java.lang.Boolean.TYPE -> false
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Byte.TYPE -> 0.toByte()
        java.lang.Character.TYPE -> ' '
        else -> null // void and every object type
    }
}
