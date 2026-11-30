package com.losk.lemacdatalab.model

/**
 * Reglas de validación. Es la ÚNICA fuente de reglas:
 * - el ViewModel del formulario las usa para mostrar el error bajo cada campo;
 * - la capa de datos las vuelve a usar antes de guardar (no se guardan registros inválidos).
 */
object Validaciones {

    fun credenciales(alias: String, password: String): String? = when {
        !Regex("[a-zA-Z0-9_]{3,24}").matches(alias.trim()) -> "Usa un alias de prueba de 3 a 24 letras, números o guion bajo."
        password.length !in 8..128 -> "La contraseña debe tener entre 8 y 128 caracteres."
        else -> null
    }

    /**
     * Valida un registro y devuelve un mensaje POR CAMPO (clave = nombre del campo del formulario).
     * Mapa vacío = registro válido.
     */
    fun registroCampos(r: Registro): Map<String, String> = buildMap {
        // Intensidad: escala común 0 a 4. En Ánimo esta intensidad es la depresión.
        if (!Escala.esValido(r.intensidad)) {
            put("intensidad", if (r.ambito == Ambito.ANIMO) "Selecciona la depresión de 0 a 4." else "Selecciona la intensidad de 0 a 4.")
        }

        if (r.categoria.isBlank()) put("categoria", "Completa el tipo de actividad o categoría.")
        else if (Catalogo.otroSinEspecificar(r.categoria)) put("categoria", "Escribe cuál es la opción «Otro».")
        else if (r.categoria.length > 200) put("categoria", "Admite hasta 200 caracteres.")

        if (r.contexto.isBlank()) put("contexto", "Completa el contexto, emoción o desencadenante.")
        else if (r.contexto.length > 200) put("contexto", "Admite hasta 200 caracteres.")

        if (r.ambito != Ambito.ANIMO) {
            if (r.estrategia.isBlank()) put("estrategia", "Selecciona una habilidad, estrategia o acción protectora.")
            else if (Catalogo.otroSinEspecificar(r.estrategia)) put("estrategia", "Escribe cuál es la opción «Otro».")
            else if (r.estrategia.length > 200) put("estrategia", "Admite hasta 200 caracteres.")
        }

        if (r.ambito == Ambito.ANIMO) {
            if (!Escala.esValido(r.elevacion)) put("elevacion", "Selecciona la elevación de 0 a 4.")
            if (r.horasSueno != null && r.horasSueno !in 0..24) put("horasSueno", "Las horas de sueño van de 0 a 24.")
        }

        if (r.ambito in listOf(Ambito.NEURODESARROLLO, Ambito.DBT) && r.resultado !in 1..5) {
            put("resultado", "Selecciona el resultado o utilidad del 1 al 5.")
        }
        if (r.ambito == Ambito.ADICCIONES && EstadoObjetivo.desde(r.resultado) == null) {
            put("resultado", "Marca el estado de tu objetivo: cumplido, parcial o no cumplido.")
        }

        if (r.nota.length > 1000) put("nota", "La nota admite hasta 1000 caracteres.")
        if (r.fecha > System.currentTimeMillis() + 60_000) put("fecha", "La fecha del registro no puede estar en el futuro.")
    }

    /** Primer error del registro (o null si es válido). Usado por la capa de datos. */
    fun registro(r: Registro): String? = registroCampos(r).values.firstOrNull()

    fun recurso(r: Recurso): String? = when {
        r.titulo.trim().length !in 3..100 -> "El título debe tener entre 3 y 100 caracteres."
        r.contenido.trim().length !in (if (r.tipo == TipoRecurso.PARAMETRO) 1..1000 else 10..5000) -> "Revisa la longitud del contenido. Los textos admiten de 10 a 5000 caracteres."
        r.tipo == TipoRecurso.PARAMETRO && (r.id != "animo-categorias" || r.ambito != Ambito.ANIMO) -> "Edita el parámetro existente «Categorías de ánimo» en el ámbito Ánimo."
        r.tipo == TipoRecurso.PARAMETRO && (r.contenido.lines().size !in 1..20 || r.contenido.lines().any { it.trim().length !in 1..40 } || r.contenido.lines().map { it.trim().lowercase() }.distinct().size != r.contenido.lines().size) -> "Usa de 1 a 20 categorías únicas, una por línea, de hasta 40 caracteres."
        r.tipo == TipoRecurso.HABILIDAD && r.ambito != Ambito.DBT -> "Las habilidades pertenecen al ámbito DBT."
        r.tipo == TipoRecurso.ESTRATEGIA && r.ambito != Ambito.NEURODESARROLLO -> "Las estrategias pertenecen a Neurodesarrollo."
        r.tipo == TipoRecurso.ACCION && r.ambito != Ambito.ADICCIONES -> "Las acciones protectoras pertenecen a Adicciones."
        else -> null
    }

    /** El catálogo base (dataset sintético) no se edita ni se elimina (contraparte 4.1). */
    fun esCatalogoBase(id: String) = CatalogoInicial.recursos.any { it.id == id }
}
