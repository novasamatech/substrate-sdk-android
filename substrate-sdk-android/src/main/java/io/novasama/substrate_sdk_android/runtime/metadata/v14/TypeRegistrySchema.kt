package io.novasama.substrate_sdk_android.runtime.metadata.v14

import io.novasama.substrate_sdk_android.scale.EncodableStruct
import io.novasama.substrate_sdk_android.scale.Schema
import io.novasama.substrate_sdk_android.scale.compactInt
import io.novasama.substrate_sdk_android.scale.dataType.EnumType
import io.novasama.substrate_sdk_android.scale.dataType.list
import io.novasama.substrate_sdk_android.scale.dataType.scalable
import io.novasama.substrate_sdk_android.scale.enum
import io.novasama.substrate_sdk_android.scale.schema
import io.novasama.substrate_sdk_android.scale.string
import io.novasama.substrate_sdk_android.scale.uint32
import io.novasama.substrate_sdk_android.scale.uint8
import io.novasama.substrate_sdk_android.scale.vector
import java.math.BigInteger

object LookupSchema : Schema<LookupSchema>() {
    val types by vector(PortableType)
}

internal fun EncodableStruct<LookupSchema>.findType(id: BigInteger): EncodableStruct<PortableType>? {
    return get(LookupSchema.types).find { it.id == id }
}

object PortableType : Schema<PortableType>() {
    val id by compactInt()
    val type by schema(RegistryType)
}

val EncodableStruct<PortableType>.id
    get() = get(PortableType.id)

val EncodableStruct<PortableType>.type
    get() = get(PortableType.type)

// Type parameters of `UncheckedExtrinsic`
internal const val EXTRINSIC_ADDRESS_PARAM = "Address"
internal const val EXTRINSIC_SIGNATURE_PARAM = "Signature"

object RegistryType : Schema<RegistryType>() {
    val path by vector(io.novasama.substrate_sdk_android.scale.dataType.string)
    val params by vector(TypeParameter)
    val def by enum(
        scalable(TypeDefComposite),
        scalable(TypeDefVariant),
        scalable(TypeDefSequence),
        scalable(TypeDefArray),
        list(io.novasama.substrate_sdk_android.scale.dataType.compactInt),
        EnumType(TypeDefEnum::class.java),
        scalable(TypeDefCompact),
        scalable(TypeDefBitSequence),
    )
    val docs by vector(io.novasama.substrate_sdk_android.scale.dataType.string)
}

val EncodableStruct<RegistryType>.path
    get() = get(RegistryType.path)

val EncodableStruct<RegistryType>.def
    get() = get(RegistryType.def)

val EncodableStruct<RegistryType>.params
    get() = get(RegistryType.params)

fun EncodableStruct<RegistryType>.paramType(name: String): BigInteger? {
    return params.find { it[TypeParameter.name] == name }?.get(TypeParameter.type)
}

fun EncodableStruct<RegistryType>.asCompositeOrNull(): EncodableStruct<TypeDefComposite>? {
    return defOrNull(TypeDefComposite)
}

internal fun EncodableStruct<RegistryType>.asVariantOrNull(): EncodableStruct<TypeDefVariant>? {
    return defOrNull(TypeDefVariant)
}

internal fun EncodableStruct<RegistryType>.asSequenceOrNull(): EncodableStruct<TypeDefSequence>? {
    return defOrNull(TypeDefSequence)
}

@Suppress("UNCHECKED_CAST")
private fun <S : Schema<S>> EncodableStruct<RegistryType>.defOrNull(schema: S): EncodableStruct<S>? {
    val typeDef = def as? EncodableStruct<*> ?: return null

    return if (typeDef.schema === schema) typeDef as EncodableStruct<S> else null
}

enum class TypeDefEnum(val localName: String) {
    bool("bool"),
    char(""),
    str(""),
    u8("u8"),
    u16("u16"),
    u32("u32"),
    u64("u64"),
    u128("u128"),
    u256("u256"),
    i8("i8"),
    i16("i16"),
    i32("i32"),
    i64("i64"),
    i128("i128"),
    i256("i256")
}

object TypeDefBitSequence : Schema<TypeDefBitSequence>() {
    val bit_store_type by compactInt()
    val bit_order_type by compactInt()
}

object TypeDefCompact : Schema<TypeDefCompact>() {
    val type by compactInt()
}

object TypeDefArray : Schema<TypeDefArray>() {
    val len by uint32()
    val type by compactInt()
}

object TypeDefSequence : Schema<TypeDefSequence>() {
    val type by compactInt()
}

object TypeDefVariant : Schema<TypeDefVariant>() {
    val variants by vector(TypeDefVariantItem)
}

object TypeDefVariantItem : Schema<TypeDefVariantItem>() {
    val name by string()
    val fields2 by vector(TypeDefCompositeField)
    val index by uint8()
    val docs by vector(io.novasama.substrate_sdk_android.scale.dataType.string)
}

object TypeDefComposite : Schema<TypeDefComposite>() {
    val fields2 by vector(TypeDefCompositeField)
}

val EncodableStruct<TypeDefComposite>.fields
    get() = get(TypeDefComposite.fields2)

fun EncodableStruct<TypeDefComposite>.fieldType(name: String): BigInteger? {
    return fields.find { it[TypeDefCompositeField.name] == name }?.get(TypeDefCompositeField.type)
}

val EncodableStruct<TypeDefCompositeField>.type
    get() = get(TypeDefCompositeField.type)

val EncodableStruct<TypeDefCompositeField>.name
    get() = get(TypeDefCompositeField.name)

object TypeDefCompositeField : Schema<TypeDefCompositeField>() {
    val name by string().optional()
    val type by compactInt()
    val typeName by string().optional()
    val docs by vector(io.novasama.substrate_sdk_android.scale.dataType.string)
}

object TypeParameter : Schema<TypeParameter>() {
    val name by string()
    val type by compactInt().optional()
}
