package io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping

import io.novasama.substrate_sdk_android.runtime.definitions.registry.TypePresetBuilder
import io.novasama.substrate_sdk_android.runtime.definitions.registry.alias
import io.novasama.substrate_sdk_android.runtime.definitions.registry.getOrCreate
import io.novasama.substrate_sdk_android.runtime.definitions.types.Type
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.aliasedAs
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericCall
import io.novasama.substrate_sdk_android.runtime.definitions.types.generics.GenericEvent
import io.novasama.substrate_sdk_android.runtime.definitions.types.instances.ExtrinsicTypes
import io.novasama.substrate_sdk_android.runtime.metadata.RuntimeTypeIds
import io.novasama.substrate_sdk_android.runtime.metadata.findType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.LookupSchema
import io.novasama.substrate_sdk_android.runtime.metadata.v14.PortableType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeDefVariant
import io.novasama.substrate_sdk_android.runtime.metadata.v14.def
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
    private val typeIds: RuntimeTypeIds
) : SiTypeMapping {

    private val callIds = lookup.findEnumWithCopies(typeIds.call, "RuntimeCall")
    private val eventIds = lookup.findEnumWithCopies(typeIds.event, "RuntimeEvent")

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>? {
        val id = originalDefinition.id

        if (id == typeIds.address) typesBuilder.alias(ExtrinsicTypes.ADDRESS, id.toString())
        if (id == typeIds.signature) typesBuilder.alias(ExtrinsicTypes.SIGNATURE, id.toString())

        return when (id) {
            in callIds -> typesBuilder.getOrCreate(GenericCall.name).aliasedAs(suggestedTypeName)
            in eventIds -> typesBuilder.getOrCreate(GenericEvent.name).aliasedAs(suggestedTypeName)
            else -> null
        }
    }

    private fun EncodableStruct<LookupSchema>.findEnumWithCopies(id: BigInteger?, typeName: String): Set<BigInteger> {
        val declaredType = id?.let(::findType) ?: error("Metadata does not declare $typeName type")
        val declaredEnum = declaredType.enumOrNull() ?: error("$typeName type $id is not an enum")

        val variantsCount = declaredEnum[TypeDefVariant.variants].size
        val declaredBytes = declaredEnum.toByteArray()

        return get(LookupSchema.types)
            .filter { type ->
                val enum = type.enumOrNull()

                // comparing sizes first to not encode every enum of the runtime
                enum != null && enum[TypeDefVariant.variants].size == variantsCount && enum.toByteArray().contentEquals(declaredBytes)
            }
            .mapTo(mutableSetOf()) { it.id }
    }

    @Suppress("UNCHECKED_CAST")
    private fun EncodableStruct<PortableType>.enumOrNull(): EncodableStruct<TypeDefVariant>? {
        val definition = type.def as? EncodableStruct<*> ?: return null

        return if (definition.schema is TypeDefVariant) definition as EncodableStruct<TypeDefVariant> else null
    }
}
