package io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping

import io.novasama.substrate_sdk_android.extensions.tryFindNonNull
import io.novasama.substrate_sdk_android.runtime.definitions.registry.TypePresetBuilder
import io.novasama.substrate_sdk_android.runtime.definitions.registry.getOrCreate
import io.novasama.substrate_sdk_android.runtime.definitions.types.Type
import io.novasama.substrate_sdk_android.runtime.definitions.types.TypeReference
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.Alias
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.Option
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.SetType
import io.novasama.substrate_sdk_android.runtime.definitions.types.composite.aliasedAs
import io.novasama.substrate_sdk_android.runtime.definitions.types.primitives.DynamicByteArray
import io.novasama.substrate_sdk_android.runtime.definitions.types.primitives.FixedByteArray
import io.novasama.substrate_sdk_android.runtime.definitions.types.primitives.u8
import io.novasama.substrate_sdk_android.runtime.definitions.types.skipAliases
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.PathMatchTypeMapping.Replacement.AliasTo
import io.novasama.substrate_sdk_android.runtime.metadata.RuntimeMetadataReader
import io.novasama.substrate_sdk_android.runtime.metadata.runtimeTypeIds
import io.novasama.substrate_sdk_android.runtime.metadata.v14.PortableType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.RegistryType
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeDefArray
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeDefComposite
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeDefSequence
import io.novasama.substrate_sdk_android.runtime.metadata.v14.TypeParameter
import io.novasama.substrate_sdk_android.runtime.metadata.v14.def
import io.novasama.substrate_sdk_android.runtime.metadata.v14.name
import io.novasama.substrate_sdk_android.runtime.metadata.v14.params
import io.novasama.substrate_sdk_android.runtime.metadata.v14.path
import io.novasama.substrate_sdk_android.runtime.metadata.v14.type
import io.novasama.substrate_sdk_android.scale.EncodableStruct
import java.math.BigInteger

interface SiTypeMapping {

    companion object // extensions

    fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>?
}

class OneOfSiTypeMapping(
    val inner: List<SiTypeMapping>
) : SiTypeMapping {

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>? {
        return inner.tryFindNonNull { it.map(originalDefinition, suggestedTypeName, typesBuilder) }
    }
}

object SiSetTypeMapping : SiTypeMapping {

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder,
    ): Type<*>? {
        val registryType = originalDefinition.type
        if (registryType.lastPathSegment != "BitFlags") return null

        val typeDef = registryType.def

        if (typeDef is EncodableStruct<*> && typeDef.schema is TypeDefComposite) {
            val typeIndex = typeDef[TypeDefComposite.fields2].firstOrNull()?.type

            if (typeIndex != null) {
                return SetType(
                    name = suggestedTypeName,
                    valueTypeReference = typesBuilder.getOrCreate(typeIndex.toString()),
                    valueList = LinkedHashMap()
                )
            }
        }

        return SetType(
            name = suggestedTypeName,
            valueTypeReference = TypeReference(null),
            valueList = LinkedHashMap()
        )
    }
}

object SiCompositeNoneToAliasTypeMapping : SiTypeMapping {

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>? {
        val typeDef = originalDefinition.type.def

        if (
            typeDef is EncodableStruct<*> &&
            typeDef.schema is TypeDefComposite
        ) {
            val fields = typeDef[TypeDefComposite.fields2]

            if (fields.size == 1 && fields.first().name == null) {
                val aliasedTypeIndex = fields.first().type.toString()
                val aliasedReference = typesBuilder.getOrCreate(aliasedTypeIndex)

                return Alias(suggestedTypeName, aliasedReference)
            }
        }

        return null
    }
}

object SiOptionTypeMapping : SiTypeMapping {

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>? {
        val path = originalDefinition.type.path

        if (path.size != 1 || path.first() != "Option") {
            return null
        }

        // always use id-based name for Options since all Options have the same apth
        val typeName = originalDefinition.id.toString()

        val innerTypeIndex = originalDefinition.type.params.firstOrNull()?.get(TypeParameter.type)
            ?: return Option(typeName, typeReference = TypeReference(null))

        return Option(typeName, typeReference = typesBuilder.getOrCreate(innerTypeIndex.toString()))
    }
}

@OptIn(ExperimentalUnsignedTypes::class)
object SiByteArrayMapping : SiTypeMapping {

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>? {
        val def = originalDefinition.type.def

        if (def is EncodableStruct<*>) {
            when (def.schema) {
                is TypeDefArray -> {
                    if (isInnerTypeU8(typesBuilder, def[TypeDefArray.type])) {
                        return FixedByteArray(
                            name = suggestedTypeName,
                            length = def[TypeDefArray.len].toInt()
                        )
                    }
                }

                is TypeDefSequence -> {
                    if (isInnerTypeU8(typesBuilder, def[TypeDefSequence.type])) {
                        return DynamicByteArray(name = suggestedTypeName)
                    }
                }
            }
        }

        return null
    }

    private fun isInnerTypeU8(typesBuilder: TypePresetBuilder, innerTypeId: BigInteger): Boolean {
        val innerType = typesBuilder[innerTypeId.toString()]

        return innerType?.skipAliases()?.value == u8
    }
}

@Deprecated("Use PathMatchTypeMapping instead")
class ReplaceTypesSiTypeMapping(
    vararg cases: Pair<String, Type<*>>
) : SiTypeMapping {

    private val casesById = cases.toMap()

    override fun map(
        originalDefinition: EncodableStruct<PortableType>,
        suggestedTypeName: String,
        typesBuilder: TypePresetBuilder
    ): Type<*>? {
        return casesById[suggestedTypeName]?.aliasedAs(suggestedTypeName)
    }
}

/**
 * Default mapping for the runtime described by [metadata], should be preferred for metadata v14 and newer.
 *
 * Call, event, address and signature are found by the references from [metadata], so this mapping
 * supports runtimes with any paths of these types and should only be used to parse types of the same [metadata].
 *
 * If v14 extrinsic does not refer to address and signature, they are searched in the type with the path of
 * `UncheckedExtrinsic`. If there is no such type, they are not registered, which is not an error here
 *
 * @throws IllegalStateException if [metadata] is pre v14 or does not declare the runtime call or event
 */
fun SiTypeMapping.Companion.default(metadata: RuntimeMetadataReader): OneOfSiTypeMapping {
    val typeIds = metadata.runtimeTypeIds()
    // v14 extrinsic may be a custom type without address and signature parameters, e.g. in Acala.
    // They are taken from `UncheckedExtrinsic` then, which is found by its path
    val extrinsicTypesFallback = if (typeIds.extrinsic == null) AddExtrinsicTypesSiTypeMapping() else null

    return OneOfSiTypeMapping(
        listOfNotNull(
            RuntimeTypesSiTypeMapping(metadata.lookup, typeIds),
            extrinsicTypesFallback,
        ) + commonMappings() + PathMatchTypeMapping(*libraryReplacements())
    )
}

/**
 * Default mapping that does not need the whole metadata. It finds call and event of the runtime by their usual paths,
 * and leaves them as plain enums if the paths are different
 */
fun SiTypeMapping.Companion.default(): OneOfSiTypeMapping {
    return OneOfSiTypeMapping(
        listOf(AddExtrinsicTypesSiTypeMapping()) +
            commonMappings() +
            PathMatchTypeMapping(*runtimeReplacements(), *libraryReplacements())
    )
}

private fun commonMappings(): List<SiTypeMapping> = listOf(
    AddRuntimeDispatchInfoSiTypeMapping(),
    SiByteArrayMapping,
    SiOptionTypeMapping,
    SiSetTypeMapping,
    SiCompositeNoneToAliasTypeMapping,
)

/**
 * Types defined by each runtime, their paths depend on the runtime
 */
private fun runtimeReplacements(): Array<PathMatchTypeMappingReplacement<String>> {
    val callAlias = AliasTo("GenericCall")
    val eventAlias = AliasTo("GenericEvent")

    return arrayOf(
        // We can use broad wild-card since only the runtime-wide call enum has such a path
        "*.RuntimeCall" to callAlias,
        // We cannot use `*.Call` wild-card since per-pallet call enums
        // have paths like `pallet_identity.pallet.Call`
        // Chains that have paths not complying with this wild-card should use mapping created from metadata
        "*runtime.Call" to callAlias,
        "*.RuntimeEvent" to eventAlias,
        // Same wild card situation as per `runtime.Call`
        "*runtime.Event" to eventAlias,
    )
}

/**
 * Types defined by Substrate crates, their paths are the same in all runtimes
 */
private fun libraryReplacements(): Array<PathMatchTypeMappingReplacement<String>> = arrayOf(
    "pallet_identity.types.Data" to AliasTo("Data"),
    "sp_runtime.generic.era.Era" to AliasTo("Era"),
)

operator fun OneOfSiTypeMapping.plus(other: SiTypeMapping): OneOfSiTypeMapping {
    return OneOfSiTypeMapping(listOf(other) + inner)
}

operator fun OneOfSiTypeMapping.plus(others: List<SiTypeMapping>): OneOfSiTypeMapping {
    return OneOfSiTypeMapping(others + inner)
}

private val EncodableStruct<RegistryType>.lastPathSegment: String?
    get() = path.lastOrNull()

private val EncodableStruct<PortableType>.id: BigInteger
    get() = get(PortableType.id)

private val EncodableStruct<PortableType>.type: EncodableStruct<RegistryType>
    get() = get(PortableType.type)
