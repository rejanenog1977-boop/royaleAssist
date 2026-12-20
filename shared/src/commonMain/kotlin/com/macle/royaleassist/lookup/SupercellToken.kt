package com.macle.royaleassist.lookup

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Saneamento e diagnóstico do token da API oficial da Supercell. Kotlin puro (commonMain).
 */
object SupercellToken {

    /**
     * Devolve só o token. Remove prefixo "Bearer", aspas, espaços, \n, \r, NBSP, zero-width,
     * BOM e qualquer caractere fora do alfabeto de um JWT (A-Z a-z 0-9 . _ - + / =).
     * O `trim()` atual só limpa as pontas; isto limpa também o MEIO e os invisíveis.
     */
    fun sanitize(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val noPrefix = raw.trim().replace(Regex("^bearer\\s*[:=]?\\s*", RegexOption.IGNORE_CASE), "")
        return noPrefix.filter {
            it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it in "._-+/="
        }
    }

    fun looksLikeJwt(token: String): Boolean =
        Regex("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]*$").matches(token)

    /**
     * IPs permitidos que a Supercell grava DENTRO do JWT (campo "cidrs"). Lista vazia se não
     * conseguir ler. É o dado que explica o "Invalid authorization".
     */
    @OptIn(ExperimentalEncodingApi::class)
    fun allowedIps(token: String): List<String> = try {
        val payload = token.split('.').getOrNull(1) ?: return emptyList()
        val json = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
            .decode(payload).decodeToString()
        val block = Regex("\"cidrs\"\\s*:\\s*\\[(.*?)]").find(json)?.groupValues?.get(1)
            ?: return emptyList()
        Regex("\"([^\"]+)\"").findAll(block).map { it.groupValues[1].removeSuffix("/32") }.toList()
    } catch (_: Exception) {
        emptyList()
    }

    /**
     * Texto curto (cabe nos 200 primeiros caracteres da mensagem do HttpStatusException)
     * explicando um 403.
     *
     * @param requiredIp IP que a Supercell enxerga: com o proxy do RoyaleAPI, é OfficialApi.PROXY_IP.
     * @param deviceIp   IP público do aparelho (ipify) ou null. Só informativo: com proxy não importa.
     */
    fun diagnose403(rawToken: String?, requiredIp: String, deviceIp: String?): String {
        val token = sanitize(rawToken)
        val ips = allowedIps(token)
        val head = when {
            token.isEmpty() -> "token vazio"
            !looksLikeJwt(token) -> "token com formato inválido; cole de novo"
            ips.isEmpty() -> "não li os IPs do token; ele precisa permitir $requiredIp"
            requiredIp !in ips -> "token NAO permite $requiredIp (permite: ${ips.joinToString()})"
            else -> "token permite $requiredIp; veja se a chave foi revogada"
        }
        return "$head | IP do aparelho: ${deviceIp ?: "?"} (irrelevante com proxy)"
    }
}
