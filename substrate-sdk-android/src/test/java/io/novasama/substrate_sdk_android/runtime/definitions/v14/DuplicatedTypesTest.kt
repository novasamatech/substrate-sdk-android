package io.novasama.substrate_sdk_android.runtime.definitions.v14

import io.novasama.substrate_sdk_android.getFileContentFromResources
import io.novasama.substrate_sdk_android.runtime.definitions.registry.TypePreset
import io.novasama.substrate_sdk_android.runtime.definitions.registry.v14Preset
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.Alias
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericCall
import io.novasama.substrate_sdk_android.runtime.definitions.types.skipAliases
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.ReplaceTypesSiTypeMapping
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.SiTypeMapping
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.default
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.plus
import io.novasama.substrate_sdk_android.runtime.metadata.RuntimeMetadataReader
import io.novasama.substrate_sdk_android.runtime.metadata.v14.LookupSchema
import io.novasama.substrate_sdk_android.runtime.metadata.v14.RegistryType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeParameter
import io.novasama.substrate_sdk_android.runtime.metadata.v14.id
import io.novasama.substrate_sdk_android.runtime.metadata.v14.type
import io.novasama.substrate_sdk_android.scale.EncodableStruct
import io.novasama.substrate_sdk_android.scale.invoke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigInteger

private const val CALL_PATH = "asset_hub_polkadot_runtime.RuntimeCall"
private const val CALL_ID = "8"
private const val CALL_COPY_ID = "53"

/**
 * Polkadot Asset Hub 2008000 describes `RuntimeCall` twice: types 8 and 53 have the same path and content
 */
class DuplicatedTypesTest {

    private val reader = RuntimeMetadataReader.read(getFileContentFromResources("asset_hub_polkadot_2008000_metadata_v15"))

    @Test
    fun `should name identical types after their path`() {
        val types = parse()

        assertEquals(GenericCall, types.resolve(CALL_PATH))
        assertEquals(CALL_PATH, types.aliasedName(CALL_ID))
        assertEquals(CALL_PATH, types.aliasedName(CALL_COPY_ID))
    }

    @Test
    fun `should apply name based mapping to every identical type`() {
        val types = parse(SiTypeMapping.default() + ReplaceTypesSiTypeMapping(CALL_PATH to GenericCall))

        assertEquals(GenericCall, types.resolve(CALL_ID))
        assertEquals(GenericCall, types.resolve(CALL_COPY_ID))
    }

    @Test
    fun `should not name types after their path when definitions differ`() {
        registryType(CALL_COPY_ID)[RegistryType.def] = registryType("0")[RegistryType.def]

        assertNull(parse()[CALL_PATH])
    }

    @Test
    fun `should not name types after their path when type parameters differ`() {
        registryType(CALL_COPY_ID)[RegistryType.params] = listOf(
            TypeParameter {
                it[TypeParameter.name] = "T"
                it[TypeParameter.type] = BigInteger.ZERO
            }
        )

        assertNull(parse()[CALL_PATH])
    }

    private fun parse(typeMapping: SiTypeMapping = SiTypeMapping.default()): TypePreset {
        return TypesParserV14.parse(reader.lookup, v14Preset(), typeMapping)
    }

    private fun registryType(id: String): EncodableStruct<RegistryType> {
        return reader.lookup[LookupSchema.types].first { it.id.toString() == id }.type
    }

    private fun TypePreset.resolve(name: String) = get(name)?.skipAliases()?.value

    private fun TypePreset.aliasedName(id: String) = (get(id)?.value as Alias).aliasedReference.value?.name
}
