package io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping

import io.novasama.substrate_sdk_android.common.assertThrows
import io.novasama.substrate_sdk_android.getFileContentFromResources
import io.novasama.substrate_sdk_android.runtime.definitions.registry.TypePreset
import io.novasama.substrate_sdk_android.runtime.definitions.registry.v14Preset
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericAccountId
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericCall
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericEvent
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.H256
import io.novasama.substrate_sdk_android.runtime.definitions.types.instances.ExtrinsicTypes
import io.novasama.substrate_sdk_android.runtime.definitions.types.skipAliases
import io.novasama.substrate_sdk_android.runtime.definitions.v14.TypesParserV14
import io.novasama.substrate_sdk_android.runtime.metadata.RuntimeMetadataReader
import io.novasama.substrate_sdk_android.runtime.metadata.v14.ExtrinsicMetadataV14
import io.novasama.substrate_sdk_android.runtime.metadata.v14.LookupSchema
import io.novasama.substrate_sdk_android.runtime.metadata.v14.PortableType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.RegistryType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeParameter
import io.novasama.substrate_sdk_android.runtime.metadata.v14.id
import io.novasama.substrate_sdk_android.runtime.metadata.v14.params
import io.novasama.substrate_sdk_android.runtime.metadata.v14.path
import io.novasama.substrate_sdk_android.runtime.metadata.v14.type
import io.novasama.substrate_sdk_android.scale.EncodableStruct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigInteger

private const val EXTRINSIC = "UncheckedExtrinsic"

private fun assertDefaultMappingFails(reader: RuntimeMetadataReader, errorPart: String) {
    val error = assertThrows<IllegalStateException> { SiTypeMapping.default(reader) }

    assertTrue(error.message, error.message!!.contains(errorPart))
}

/**
 * The same runtime types should be found in every metadata version regardless of their paths
 */
@RunWith(Parameterized::class)
class RuntimeTypesMappingTest(metadataFile: String) {

    companion object {

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun metadataFiles() = listOf(
            "coretime_polkadot_2008000_metadata_v14",
            "asset_hub_polkadot_2008000_metadata_v15",
            "asset_hub_polkadot_2008000_metadata_v16"
        )
    }

    private val reader = RuntimeMetadataReader.read(getFileContentFromResources(metadataFile))

    private val calls = typesNamed("RuntimeCall")
    private val events = typesNamed("RuntimeEvent")
    private val extrinsic = typesNamed(EXTRINSIC).single()

    @Test
    fun `should map calls with custom path`() {
        calls.forEach { it.rename("custom.AllCalls") }

        assertAllResolveTo(GenericCall, calls)
    }

    @Test
    fun `should map copy of call that has its own path`() {
        calls.last().rename("custom.CachedCall")

        assertAllResolveTo(GenericCall, calls)
    }

    @Test
    fun `should map event with custom path`() {
        events.forEach { it.rename("custom.AllEvents") }

        assertAllResolveTo(GenericEvent, events)
    }

    @Test
    fun `should not map call of another runtime`() {
        val anotherCall = typesNamed("MultiAddress").first()
        anotherCall.rename("relay_runtime.RuntimeCall")

        assertNotEquals(GenericCall, parse().resolve(anotherCall.id.toString()))
    }

    @Test
    fun `should find address and signature`() {
        val expected = parse(SiTypeMapping.default())
        val actual = parse()

        listOf(ExtrinsicTypes.ADDRESS, ExtrinsicTypes.SIGNATURE).forEach {
            assertNotNull(actual.resolve(it))
            assertEquals(expected.resolve(it)?.name, actual.resolve(it)?.name)
        }
    }

    @Test
    fun `should find address and signature when extrinsic has custom path`() {
        extrinsic.rename("custom.Extrinsic")
        val types = parse()

        assertEquals("sp_runtime.multiaddress.MultiAddress", types.resolve(ExtrinsicTypes.ADDRESS)?.name)
        assertEquals("sp_runtime.MultiSignature", types.resolve(ExtrinsicTypes.SIGNATURE)?.name)
    }

    @Test
    fun `should find address and signature when custom mapping replaces them`() {
        val customMapping = ReplaceTypesSiTypeMapping(
            "sp_runtime.multiaddress.MultiAddress" to GenericAccountId,
            "sp_runtime.MultiSignature" to H256
        )
        val types = parse(SiTypeMapping.default(reader) + customMapping)

        assertEquals(GenericAccountId, types.resolve(ExtrinsicTypes.ADDRESS))
        assertEquals(H256, types.resolve(ExtrinsicTypes.SIGNATURE))
    }

    @Test
    fun `should fail when call type is not an enum`() {
        calls.forEach { it.type[RegistryType.def] = extrinsic.type[RegistryType.def] }

        assertDefaultMappingFails(reader, "RuntimeCall")
    }

    private fun parse(typeMapping: SiTypeMapping = SiTypeMapping.default(reader)): TypePreset {
        return TypesParserV14.parse(reader.lookup, v14Preset(), typeMapping)
    }

    private fun assertAllResolveTo(expected: Any, actual: List<EncodableStruct<PortableType>>) {
        val types = parse()

        assertTrue(actual.isNotEmpty())
        actual.forEach { assertEquals(expected, types.resolve(it.id.toString())) }
    }

    private fun typesNamed(name: String) = reader.lookup[LookupSchema.types].filter { it.type.path.lastOrNull() == name }

    private fun EncodableStruct<PortableType>.rename(path: String) {
        type[RegistryType.path] = path.split(".")
    }

    private fun TypePreset.resolve(name: String) = get(name)?.skipAliases()?.value
}

class RuntimeTypesMappingPreV14Test {

    @Test
    fun `should fail for metadata before v14`() {
        val reader = RuntimeMetadataReader.read(getFileContentFromResources("westend_metadata"))

        assertDefaultMappingFails(reader, "pre v14")
    }
}

/**
 * v14 does not declare the runtime types, they are only found through other types
 */
class RuntimeTypesMappingV14Test {

    private val reader = RuntimeMetadataReader.read(getFileContentFromResources("coretime_polkadot_2008000_metadata_v14"))

    @Test
    fun `should fail when extrinsic has no call parameter`() {
        val extrinsic = type(EXTRINSIC)
        extrinsic[RegistryType.params] = extrinsic.params.filter { it[TypeParameter.name] != "Call" }

        assertDefaultMappingFails(reader, "RuntimeCall")
    }

    @Test
    fun `should report id of declared call that is not described`() {
        val callParameter = type(EXTRINSIC).params.first { it[TypeParameter.name] == "Call" }
        callParameter[TypeParameter.type] = BigInteger.valueOf(99999)

        assertDefaultMappingFails(reader, "99999")
    }

    @Test
    fun `should fail when event record has no event`() {
        type("EventRecord")[RegistryType.def] = type("AccountId32")[RegistryType.def]

        assertDefaultMappingFails(reader, "RuntimeEvent")
    }

    @Test
    fun `should find address by extrinsic path when extrinsic type has no address parameter`() {
        val extrinsic = type(EXTRINSIC)
        val wrapper = type("AccountId32")
        // Acala-like extrinsic: own type with the call only, `UncheckedExtrinsic` is described separately
        wrapper[RegistryType.params] = extrinsic.params.filter { it[TypeParameter.name] == "Call" }
        setExtrinsicType(reader, idOf("AccountId32"))

        val types = TypesParserV14.parse(reader.lookup, v14Preset(), SiTypeMapping.default(reader))

        assertNotNull(types[ExtrinsicTypes.ADDRESS])
        assertNotNull(types[ExtrinsicTypes.SIGNATURE])
    }

    private fun setExtrinsicType(reader: RuntimeMetadataReader, id: BigInteger) {
        val metadata = reader.metadataPostV14
        @Suppress("UNCHECKED_CAST")
        val extrinsic = metadata[metadata.schema.extrinsic]
            as EncodableStruct<ExtrinsicMetadataV14>

        extrinsic[ExtrinsicMetadataV14.type] = id
    }

    private fun portableType(name: String) = reader.lookup[LookupSchema.types].first { it.type.path.lastOrNull() == name }

    private fun type(name: String) = portableType(name).type

    private fun idOf(name: String) = portableType(name).id
}
