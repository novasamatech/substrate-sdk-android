package io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping

import io.novasama.substrate_sdk_android.runtime.definitions.registry.TypePresetBuilder
import io.novasama.substrate_sdk_android.runtime.definitions.registry.alias
import io.novasama.substrate_sdk_android.runtime.definitions.registry.getOrCreate
import io.novasama.substrate_sdk_android.runtime.definitions.types.Type
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.Alias
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.aliasedAs
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericCall
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericEvent
import io.novasama.substrate_sdk_android.runtime.definitions.types.instances.ExtrinsicTypes
import io.novasama.substrate_sdk_android.runtime.metadata.RuntimeTypeIds
import io.novasama.substrate_sdk_android.runtime.metadata.v14.LookupSchema
import io.novasama.substrate_sdk_android.runtime.metadata.v14.PortableType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeDefVariant
import io.novasama.substrate_sdk_android.runtime.metadata.v14.asVariantOrNull
import io.novasama.substrate_sdk_android.runtime.metadata.v14.findType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.id
import io.novasama.substrate_sdk_android.runtime.metadata.v14.type
import io.novasama.substrate_sdk_android.scale.EncodableStruct
import io.novasama.substrate_sdk_android.scale.toByteArray
import java.math.BigInteger

/**
 * Maps call, event, address and signature of the runtime by the ids declared in metadata, so their paths do not matter.
 *
 * Metadata may describe the call or the event several times, all types with the same variants are mapped
 *
 * @throws IllegalStateException if metadata does not declare the call or the event.
 * Without them nested calls and events would be silently parsed as plain enums
 */
internal class RuntimeTypesSiTypeMapping(
    lookup: EncodableStruct<LookupSchema>,
    typeIds: RuntimeTypeIds
) : SiTypeMapping {

    private val callIds = lookup.findEnumWithCopies(typeIds.call, "RuntimeCall")
    private val eventIds = lookup.findEnumWithCopies(typeIds.event, "RuntimeEvent")

    private val extrinsicTypes = typeIds.extrinsic
        ?.let { mapOf(ExtrinsicTypes.ADDRESS to it.address.toString(), ExtrinsicTypes.SIGNATURE to it.signature.toString()) }
        .orEmpty()

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>? {
        // Not bound to the address and signature types, since other mappings may replace them before this one is called.
        // Aliases that point to other types are overwritten, since the ids declared in metadata take precedence
        extrinsicTypes.forEach { (name, typeId) -> typesBuilder.ensureAlias(name, typeId) }

        return when (originalDefinition.id) {
            in callIds -> typesBuilder.getOrCreate(GenericCall.name).aliasedAs(suggestedTypeName)
            in eventIds -> typesBuilder.getOrCreate(GenericEvent.name).aliasedAs(suggestedTypeName)
            else -> null
        }
    }

    private fun TypePresetBuilder.ensureAlias(alias: String, original: String) {
        val currentAlias = get(alias)?.value as? Alias

        if (currentAlias?.aliasedReference !== getOrCreate(original)) alias(alias, original)
    }

    private fun EncodableStruct<LookupSchema>.findEnumWithCopies(id: BigInteger?, typeName: String): Set<BigInteger> {
        val typeId = id ?: error("Metadata does not declare $typeName type")
        val declaredType = findType(typeId) ?: error("$typeName type $typeId is missing in metadata lookup")
        val declaredEnum = declaredType.type.asVariantOrNull() ?: error("$typeName type $typeId is not an enum")

        val variantsCount = declaredEnum[TypeDefVariant.variants].size
        val declaredBytes = declaredEnum.toByteArray()

        return get(LookupSchema.types)
            .filter { type ->
                val enum = type.type.asVariantOrNull()

                // comparing sizes first to not encode every enum of the runtime
                enum != null && enum[TypeDefVariant.variants].size == variantsCount && enum.toByteArray().contentEquals(declaredBytes)
            }
            .mapTo(mutableSetOf()) { it.id }
    }
}
