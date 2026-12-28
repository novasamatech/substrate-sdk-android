package io.novasama.substrate_sdk_android.runtime.metadata

import io.novasama.substrate_sdk_android.runtime.metadata.v14.ExtrinsicMetadataV14
import io.novasama.substrate_sdk_android.runtime.metadata.v14.LookupSchema
import io.novasama.substrate_sdk_android.runtime.metadata.v14.PortableType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.RegistryType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.RuntimeMetadataSchemaV14
import io.novasama.substrate_sdk_android.runtime.metadata.v14.StorageEntryMetadataV14
import io.novasama.substrate_sdk_android.runtime.metadata.v14.StorageMetadataV14
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeDefSequence
import io.novasama.substrate_sdk_android.runtime.metadata.v14.asCompositeOrNull
import io.novasama.substrate_sdk_android.runtime.metadata.v14.asSequenceOrNull
import io.novasama.substrate_sdk_android.runtime.metadata.v14.fieldType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.id
import io.novasama.substrate_sdk_android.runtime.metadata.v14.paramType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.type
import io.novasama.substrate_sdk_android.runtime.metadata.v15.ExtrinsicMetadataV15
import io.novasama.substrate_sdk_android.runtime.metadata.v15.RuntimeMetadataSchemaV15
import io.novasama.substrate_sdk_android.runtime.metadata.v16.ExtrinsicMetadataV16
import io.novasama.substrate_sdk_android.runtime.metadata.v16.OuterEnumsV16
import io.novasama.substrate_sdk_android.runtime.metadata.v16.RuntimeMetadataSchemaV16
import io.novasama.substrate_sdk_android.scale.EncodableStruct
import java.math.BigInteger

/**
 * Ids of the types that every runtime defines on its own.
 *
 * Paths of these types depend on the runtime, so the ids are taken from the places where metadata refers to the types.
 * Id is null when metadata has no such reference
 */
internal class RuntimeTypeIds(
    val call: BigInteger?,
    val event: BigInteger?,
    val extrinsic: ExtrinsicTypeIds?
)

internal class ExtrinsicTypeIds(
    val address: BigInteger,
    val signature: BigInteger
)

internal fun RuntimeMetadataReader.runtimeTypeIds(): RuntimeTypeIds {
    return when (metadata.schema) {
        is RuntimeMetadataSchemaV14 -> {
            // v14 only declares the extrinsic, its parts are the type parameters
            val extrinsicTypeId = metadata[RuntimeMetadataSchemaV14.extrinsic][ExtrinsicMetadataV14.type]
            val extrinsicType = lookup.findType(extrinsicTypeId)?.type

            RuntimeTypeIds(
                call = extrinsicType?.paramType("Call"),
                event = systemEventTypeId(),
                extrinsic = extrinsicType?.extrinsicTypeIds()
            )
        }

        is RuntimeMetadataSchemaV15 -> {
            val extrinsic = metadataV15[RuntimeMetadataSchemaV15.extrinsic]

            RuntimeTypeIds(
                call = extrinsic[ExtrinsicMetadataV15.callType],
                event = systemEventTypeId(),
                extrinsic = ExtrinsicTypeIds(
                    address = extrinsic[ExtrinsicMetadataV15.addressType],
                    signature = extrinsic[ExtrinsicMetadataV15.signatureType]
                )
            )
        }

        is RuntimeMetadataSchemaV16 -> {
            val extrinsic = metadataV16[RuntimeMetadataSchemaV16.extrinsic]

            RuntimeTypeIds(
                call = extrinsic[ExtrinsicMetadataV16.callType],
                event = metadataV16[RuntimeMetadataSchemaV16.outerEnums][OuterEnumsV16.eventEnumType],
                extrinsic = ExtrinsicTypeIds(
                    address = extrinsic[ExtrinsicMetadataV16.addressType],
                    signature = extrinsic[ExtrinsicMetadataV16.signatureType]
                )
            )
        }

        else -> error("Metadata is pre v14, type ids are not available")
    }
}

internal fun EncodableStruct<LookupSchema>.findType(id: BigInteger): EncodableStruct<PortableType>? {
    return get(LookupSchema.types).find { it.id == id }
}

private fun EncodableStruct<RegistryType>.extrinsicTypeIds(): ExtrinsicTypeIds? {
    return ExtrinsicTypeIds(
        address = paramType("Address") ?: return null,
        signature = paramType("Signature") ?: return null
    )
}

/**
 * `System.Events` is `Vec<EventRecord>`, where `EventRecord` holds the event in its `event` field
 */
private fun RuntimeMetadataReader.systemEventTypeId(): BigInteger? {
    val systemPallet = metadataPostV14[metadataPostV14.schema.pallets].find { it[it.schema.name] == "System" }
    val storage = systemPallet?.let { it[it.schema.storage] }
    val eventsEntry = storage?.get(StorageMetadataV14.entries)?.find { it[StorageEntryMetadataV14.name] == "Events" }
    val eventsType = (eventsEntry?.get(StorageEntryMetadataV14.type) as? BigInteger)?.let(lookup::findType)
    val eventRecordType = eventsType?.type?.asSequenceOrNull()?.get(TypeDefSequence.type)?.let(lookup::findType)

    return eventRecordType?.type?.asCompositeOrNull()?.fieldType("event")
}
