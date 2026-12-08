package ru.privatenull.pnauth.security.password;

/**
 * Один шаг {@link HashAlgorithm#LEGACY_CHAIN}: ничего не делает, добавляет соль в конец накопленной
 * строки, или пропускает накопленное через дайджест. Своя нумерация, не совпадает с исходным форматом
 * плагина, из которого цепочка перенесена — она пересобирается при импорте.
 */
public enum LegacyChainStep {
    NONE,
    SALT,
    MD5,
    SHA1,
    SHA224,
    SHA256,
    SHA384,
    SHA512,
    SHA3_224,
    SHA3_256,
    SHA3_384,
    SHA3_512,
    // Ниже — шаги, добавленные позже. Новые только в конец: в базе хранятся номера.
    MD2,
    MD4,
    TIGER,
    BLAKE2B_160,
    BLAKE2B_256,
    BLAKE2B_384,
    BLAKE2B_512,
    WHIRLPOOL
}
