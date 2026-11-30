package com.losk.lemacdatalab.session

/**
 * Cierre automático de sesión (contraparte 2.2): la sesión vence tras 5 minutos sin uso,
 * cuente o no el tiempo que la app estuvo en segundo plano.
 *
 * Es lógica pura (recibe la hora como parámetro) para poder probarla con JUnit.
 * MainActivity llama a [registrarActividad] cada vez que el usuario toca la pantalla
 * y consulta [vencida] al volver a primer plano y cada pocos segundos.
 */
class SesionInactividad(private val limiteMs: Long = LIMITE_POR_DEFECTO_MS) {
    /** Hora (en milisegundos) del último toque del usuario. 0 = sin actividad registrada. */
    var ultimaActividad: Long = 0L
        private set

    fun registrarActividad(ahora: Long) {
        ultimaActividad = ahora
    }

    fun vencida(ahora: Long): Boolean = ultimaActividad > 0 && ahora - ultimaActividad >= limiteMs

    fun reiniciar() {
        ultimaActividad = 0L
    }

    companion object {
        const val LIMITE_POR_DEFECTO_MS = 5 * 60 * 1000L
    }
}
