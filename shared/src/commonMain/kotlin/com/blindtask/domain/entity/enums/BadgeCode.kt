package com.blindtask.domain.entity.enums

enum class BadgeCode(val title: String, val description: String, val progressTarget: Int) {
    MORNING_WARRIOR(
        title = "Guerreiro da Manhã",
        description = "Conclua 3 tarefas antes do meio-dia no mesmo dia",
        progressTarget = 3,
    ),
    RESILIENT(
        title = "Resistente",
        description = "5 dias consecutivos sem adiar nenhuma tarefa",
        progressTarget = 5,
    ),
    URGENT_HUNTER(
        title = "Caçador Urgente",
        description = "Conclua 10 tarefas urgentes acumuladas",
        progressTarget = 10,
    ),
    CONSISTENT_FINISHER(
        title = "Finalizador Consistente",
        description = "Conclua ao menos 1 tarefa por 7 dias consecutivos",
        progressTarget = 7,
    ),
}
