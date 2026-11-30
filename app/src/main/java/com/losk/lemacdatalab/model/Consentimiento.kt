package com.losk.lemacdatalab.model

/**
 * Consentimiento informado (contraparte 2.1): sin consentimiento aceptado no se puede registrar.
 * Se guarda la versión aceptada y la fecha; el usuario puede revisarlo en Perfil → «Mis datos».
 */
data class Consentimiento(val version: String, val fechaAceptacion: Long)

object TextoConsentimiento {
    const val VERSION = "1.0"

    val puntos = listOf(
        "Lemac DataLab es un MVP académico de autorregistro. No entrega diagnósticos, no indica tratamientos y no es un servicio de urgencias.",
        "Nadie revisa tus registros en tiempo real. Si estás en riesgo, llama al *4141, a Salud Responde (600 360 7777) o al SAMU (131).",
        "Usa solamente datos ficticios o sintéticos: un alias de prueba y situaciones inventadas. No ingreses nombres reales, RUT, diagnósticos ni datos de contacto.",
        "Tus registros se guardan cifrados en este dispositivo. Si vinculas la API de prueba, se sincronizan con ese servidor de prueba.",
        "Puedes corregir o eliminar tus registros cuando quieras. Cada corrección conserva la versión anterior con su fecha.",
        "La sesión se cierra sola después de 5 minutos sin uso."
    )
}
