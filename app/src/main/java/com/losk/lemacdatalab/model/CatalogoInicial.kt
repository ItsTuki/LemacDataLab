package com.losk.lemacdatalab.model

/**
 * Catálogo base del dataset sintético. Es cerrado: no se edita ni se elimina.
 * Los formularios agregan siempre la opción «Otro (especificar)».
 */
object CatalogoInicial {
    val recursos = listOf(
        Recurso("nd-pausa", Ambito.NEURODESARROLLO, TipoRecurso.ESTRATEGIA, "Pausa planificada", "Ejemplo de prueba: anota una pausa en una tarea ficticia y registra cómo percibiste el resultado.", pendiente = false),
        Recurso("nd-organizar", Ambito.NEURODESARROLLO, TipoRecurso.ESTRATEGIA, "Organizar pasos", "Ejemplo de prueba: divide una rutina ficticia en pasos y registra qué parte realizaste.", pendiente = false),
        Recurso("nd-texto", Ambito.NEURODESARROLLO, TipoRecurso.TEXTO, "Rutinas y contexto", "Este módulo organiza autorreportes de rutinas, tareas y situaciones de sobrecarga. La intensidad (0 a 4) y el resultado expresan la percepción del usuario de prueba.", pendiente = false),
        Recurso("dbt-atencion", Ambito.DBT, TipoRecurso.HABILIDAD, "Atención plena", "Entrada ilustrativa del catálogo académico: registra una práctica de atención y una emoción o situación ficticia. Puntúa su utilidad percibida. El contenido requiere revisión del responsable de contenidos.", pendiente = false),
        Recurso("dbt-regulacion", Ambito.DBT, TipoRecurso.HABILIDAD, "Regulación emocional", "Entrada ilustrativa: registra la habilidad practicada, la emoción o situación y la utilidad que percibió el usuario de prueba.", pendiente = false),
        Recurso("dbt-tolerancia", Ambito.DBT, TipoRecurso.HABILIDAD, "Tolerancia al malestar", "Entrada ilustrativa del catálogo DBT para probar el diario de habilidades. Usa una situación sintética y registra intensidad y utilidad percibida.", pendiente = false),
        Recurso("animo-texto", Ambito.ANIMO, TipoRecurso.TEXTO, "Cómo leer tus check-ins", "Cada check-in registra depresión y elevación por separado (0 a 4), horas de sueño, contexto y una nota opcional. En «Mi evolución» se ven como dos líneas para mostrar estados mixtos. Las escalas son de autorreporte y no son resultados clínicos.", pendiente = false),
        Recurso("animo-ejercicio", Ambito.ANIMO, TipoRecurso.EJERCICIO, "Un check-in de prueba", "Usa un escenario ficticio: elige depresión y elevación de 0 a 4, indica tus horas de sueño y un contexto, y guarda. Luego revisa el gráfico en «Mi evolución».", pendiente = false),
        Recurso("animo-categorias", Ambito.ANIMO, TipoRecurso.PARAMETRO, "Categorías de ánimo", "Muy bajo\nBajo\nNeutral\nBueno\nMuy bueno", pendiente = false),
        Recurso("ad-pausa", Ambito.ADICCIONES, TipoRecurso.ACCION, "Hacer una pausa", "Acción de ejemplo del catálogo sintético. Permite probar el registro de un impulso, su desencadenante y el estado del objetivo.", pendiente = false),
        Recurso("ad-contacto", Ambito.ADICCIONES, TipoRecurso.ACCION, "Contactar apoyo de prueba", "Acción ficticia para demostrar el registro. No se realizan llamadas ni se almacenan datos de contacto.", pendiente = false),
        Recurso("ad-objetivo", Ambito.ADICCIONES, TipoRecurso.TEXTO, "Objetivo personal de prueba", "El objetivo viene definido en tu perfil, como lo haría tu profesional tratante (dato ficticio). En cada registro de Adicciones solo marcas si lo cumpliste, lo cumpliste parcialmente o no lo cumpliste.", pendiente = false)
    )

    /** Objetivo predefinido que se asigna a cada cuenta de prueba (mismo id en la app y en la API). */
    fun objetivoPredefinido(cuentaId: String, alias: String) = Objetivo(
        id = "objetivo-${alias.lowercase()}",
        usuarioId = cuentaId,
        descripcion = "Objetivo de prueba: sostener la acción protectora acordada cada día (dato ficticio).",
        meta = 7,
        pendiente = false
    )

    /** Contacto de apoyo personal FICTICIO para el aviso de valores críticos. */
    const val CONTACTO_APOYO_NOMBRE = "Contacto de apoyo (ficticio)"
    const val CONTACTO_APOYO_TELEFONO = "+56 9 0000 0000"
}
