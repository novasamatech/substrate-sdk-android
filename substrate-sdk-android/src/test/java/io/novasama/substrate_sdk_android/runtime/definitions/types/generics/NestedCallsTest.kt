package io.novasama.substrate_sdk_android.runtime.definitions.types.generics

import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.runtime.definitions.types.fromHex
import io.novasama.substrate_sdk_android.runtime.definitions.types.toHex
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.SiTypeMapping
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.default
import io.novasama.substrate_sdk_android.runtime.metadata.MetadataTestCommon.buildPost14TestRuntime
import io.novasama.substrate_sdk_android.runtime.metadata.RuntimeMetadataReader
import io.novasama.substrate_sdk_android.runtime.metadata.call
import io.novasama.substrate_sdk_android.runtime.metadata.module
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Expected bytes are encoded with py-scale-codec from the same metadata
 */
@RunWith(Parameterized::class)
class NestedCallsTest(
    metadataFile: String,
    mappingName: String,
    typeMapping: (RuntimeMetadataReader) -> SiTypeMapping,
    private val batchAllHex: String,
    private val proxyHex: String
) {

    companion object {

        private val typeMappings = listOf<Pair<String, (RuntimeMetadataReader) -> SiTypeMapping>>(
            "mapping by path" to { SiTypeMapping.default() },
            "mapping by metadata" to { SiTypeMapping.default(it) }
        )

        @JvmStatic
        @Parameterized.Parameters(name = "{0}, {1}")
        fun parameters() = runtimes.flatMap { (metadataFile, batchAllHex, proxyHex) ->
            typeMappings.map { (name, mapping) -> arrayOf(metadataFile, name, mapping, batchAllHex, proxyHex) }
        }

        private val runtimes = listOf(
            // `RuntimeCall` is described twice under the same path: directly and via `CachedCall<RuntimeCall>`
            arrayOf(
                "coretime_polkadot_2008000_metadata_v14",
                "0x280208000704010007080203",
                "0x2a000011111111111111111111111111111111111111111111111111111111111111110000070401"
            ),
            arrayOf(
                "asset_hub_polkadot_2008000_metadata_v15",
                "0x280208000704010007080203",
                "0x2a000011111111111111111111111111111111111111111111111111111111111111110000070401"
            ),
            arrayOf(
                "asset_hub_polkadot_2008000_metadata_v16",
                "0x280208000704010007080203",
                "0x2a000011111111111111111111111111111111111111111111111111111111111111110000070401"
            ),
            // `RuntimeCall` is described once
            arrayOf(
                "westend_metadata_v14",
                "0x100208000704010007080203",
                "0x16000011111111111111111111111111111111111111111111111111111111111111110000070401"
            ),
            // Path ends with `runtime.Call`
            arrayOf(
                "polkadot_metadata_v14",
                "0x1a0208000904010009080203",
                "0x1d0011111111111111111111111111111111111111111111111111111111111111110000090401"
            )
        )
    }

    private val runtime = buildPost14TestRuntime(metadataFile, typeMapping)

    @Test
    fun `should encode nested calls`() {
        val batch = callOf("Utility", "batch_all", mapOf("calls" to listOf(remark("0x01"), remark("0x0203"))))

        assertEquals(batchAllHex, GenericCall.toHex(runtime, batch))
    }

    @Test
    fun `should decode nested calls`() {
        val batch = GenericCall.fromHex(runtime, batchAllHex)
        val (firstCall, secondCall) = batch.arguments["calls"] as List<*>

        assertRemark("0x01", firstCall)
        assertRemark("0x0203", secondCall)
    }

    @Test
    fun `should decode and encode back call nested in proxy`() {
        val proxyCall = GenericCall.fromHex(runtime, proxyHex)

        assertRemark("0x01", proxyCall.arguments["call"])
        assertEquals(proxyHex, GenericCall.toHex(runtime, proxyCall))
    }

    private fun remark(contentHex: String): GenericCall.Instance {
        return callOf("System", "remark_with_event", mapOf("remark" to contentHex.fromHex()))
    }

    private fun callOf(moduleName: String, callName: String, arguments: Map<String, Any?>): GenericCall.Instance {
        val module = runtime.metadata.module(moduleName)

        return GenericCall.Instance(module, module.call(callName), arguments)
    }

    private fun assertRemark(expectedContentHex: String, actual: Any?) {
        val call = actual as GenericCall.Instance

        assertEquals("System", call.module.name)
        assertEquals("remark_with_event", call.function.name)
        assertArrayEquals(expectedContentHex.fromHex(), call.arguments["remark"] as ByteArray)
    }
}
