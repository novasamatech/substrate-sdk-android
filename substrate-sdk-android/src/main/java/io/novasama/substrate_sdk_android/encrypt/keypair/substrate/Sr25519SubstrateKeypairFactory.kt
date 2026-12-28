package io.novasama.substrate_sdk_android.encrypt.keypair.substrate

import io.novasama.substrate_sdk_android.encrypt.Sr25519
import io.novasama.substrate_sdk_android.encrypt.junction.Junction
import io.novasama.substrate_sdk_android.encrypt.junction.JunctionType
import io.novasama.substrate_sdk_android.encrypt.keypair.Keypair
import io.novasama.substrate_sdk_android.encrypt.keypair.KeypairFactory

class Sr25519Keypair(
    override val privateKey: ByteArray,
    override val publicKey: ByteArray,
    val nonce: ByteArray
) : Keypair

object Sr25519SubstrateKeypairFactory : KeypairFactory<Sr25519Keypair> {
    override fun deriveFromSeed(seed: ByteArray): Sr25519Keypair {
        val keypairBytes = Sr25519.keypairFromSeed(seed)

        return decodeSr25519Keypair(keypairBytes)
    }

    fun createKeypairFromSecret(secret: ByteArray): Sr25519Keypair {
        val publicKey = Sr25519.getPublicKeyFromSecret(secret)
        val keypairBytes = secret + publicKey
        return decodeSr25519Keypair(keypairBytes)
    }

    override fun deriveChild(parent: Sr25519Keypair, junction: Junction): Sr25519Keypair {
        return when (junction.type) {
            JunctionType.SOFT -> deriveSr25519SoftKeypair(junction.chaincode, parent)
            JunctionType.HARD -> deriveSr25519HardKeypair(junction.chaincode, parent)
        }
    }

    private fun deriveSr25519SoftKeypair(
        chaincode: ByteArray,
        previousKeypair: Sr25519Keypair
    ): Sr25519Keypair {
        val keypair = previousKeypair.privateKey + previousKeypair.nonce + previousKeypair.publicKey
        val newKeypairbytes = Sr25519.deriveKeypairSoft(keypair, chaincode)

        return decodeSr25519Keypair(newKeypairbytes)
    }

    private fun deriveSr25519HardKeypair(
        chaincode: ByteArray,
        previousKeypair: Sr25519Keypair
    ): Sr25519Keypair {
        val keypair = previousKeypair.privateKey + previousKeypair.nonce + previousKeypair.publicKey
        val newKeypairbytes = Sr25519.deriveKeypairHard(keypair, chaincode)

        return decodeSr25519Keypair(newKeypairbytes)
    }

    private fun decodeSr25519Keypair(bytes: ByteArray): Sr25519Keypair {
        val privateKey = bytes.copyOfRange(0, 32)
        val nonce = bytes.copyOfRange(32, 64)
        val publicKey = bytes.copyOfRange(64, bytes.size)
        return Sr25519Keypair(
            privateKey,
            publicKey,
            nonce
        )
    }
}

fun Sr25519SubstrateKeypairFactory.getPublicKeyFromSeed(seed: ByteArray): ByteArray {
    return deriveFromSeed(seed).publicKey
}
