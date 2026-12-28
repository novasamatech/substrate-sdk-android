package io.novasama.substrate_sdk_android.runtime.metadata

import io.novasama.substrate_sdk_android.getFileContentFromResources
import io.novasama.substrate_sdk_android.runtime.RuntimeSnapshot
import io.novasama.substrate_sdk_android.runtime.definitions.dynamic.DynamicTypeResolver
import io.novasama.substrate_sdk_android.runtime.definitions.registry.TypeRegistry
import io.novasama.substrate_sdk_android.runtime.definitions.registry.v14Preset
import io.novasama.substrate_sdk_android.runtime.definitions.v14.TypesParserV14
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.SiTypeMapping
import io.novasama.substrate_sdk_android.runtime.definitions.v14.typeMapping.default
import io.novasama.substrate_sdk_android.runtime.metadata.builder.VersionedRuntimeBuilder

object MetadataTestCommon {

    fun buildPost14TestRuntime(
        fileName: String,
        typeMapping: (RuntimeMetadataReader) -> SiTypeMapping = { SiTypeMapping.default() }
    ): RuntimeSnapshot {
        val inHex = getFileContentFromResources(fileName)
        val metadataReader = RuntimeMetadataReader.read(inHex)

        val typePreset = TypesParserV14.parse(
            lookup = metadataReader.lookup,
            typePreset = v14Preset(),
            typeMapping = typeMapping(metadataReader)
        )

        val typeRegistry = TypeRegistry(
            typePreset,
            DynamicTypeResolver.defaultCompoundResolver()
        )
        val metadata = VersionedRuntimeBuilder.buildMetadata(metadataReader, typeRegistry)

        return RuntimeSnapshot(typeRegistry, metadata)
    }
}
