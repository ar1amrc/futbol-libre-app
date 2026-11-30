---
name: sdd
description: Metodología Spec-Driven Development con requisitos en sintaxis EARS
---

# Guía de Especificaciones (SDD)

## Estructura obligatoria de `specs/NNN-nombre/spec.md`
1. **Estado**: `borrador` | `aprobado` | `completado`
2. **Contexto y Objetivo**: Qué problema resuelve y por qué.
3. **Usuarios e Historias de Usuario**: Quién usa la funcionalidad y qué valor obtiene.
4. **Requisitos Funcionales (`RF-01`, `RF-02`...)**: Redactados estrictamente en **notación EARS** en español:
   - *Ubiquitous*: `El sistema DEBERÁ [acción].`
   - *Event-driven*: `CUANDO [evento], el sistema DEBERÁ [acción].`
   - *State-driven*: `MIENTRAS [estado], el sistema DEBERÁ [acción].`
   - *Unwanted behavior*: `SI [condición de error], ENTONCES el sistema DEBERÁ [acción].`
5. **Requisitos No Funcionales**: Rendimiento, accesibilidad, seguridad, compatibilidad.
6. **Casos Límite y Fuera de Alcance**: Qué ocurre en escenarios extremos y qué NO se construye en esta versión.
7. **Dudas Abiertas**: Marcadas como `[NECESITA ACLARACIÓN]` hasta que el usuario responda.
