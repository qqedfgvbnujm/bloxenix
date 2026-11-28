package com.bloxenix.player.engine.scripting

import org.luaj.vm2.Globals
import org.luaj.vm2.LuaValue
import org.luaj.vm2.lib.jse.JsePlatform
class LuaScriptEngine {

    private val globals: Globals = JsePlatform.standardGlobals()
    private var onLogListener: ((String) -> Unit)? = null

    init {
        globals.set("print", object : org.luaj.vm2.lib.OneArgFunction() {
            override fun call(arg: LuaValue): LuaValue {
                onLogListener?.invoke(arg.tojstring())
                return LuaValue.NIL
            }
        })
    }

    fun setLogListener(listener: (String) -> Unit) {
        onLogListener = listener
    }

    fun runScript(source: String): Result<LuaValue> {
        return try {
            val chunk = globals.load(source)
            Result.success(chunk.call())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun registerFunction(name: String, function: (LuaValue) -> LuaValue) {
        globals.set(name, object : org.luaj.vm2.lib.OneArgFunction() {
            override fun call(arg: LuaValue): LuaValue = function(arg)
        })
    }
}