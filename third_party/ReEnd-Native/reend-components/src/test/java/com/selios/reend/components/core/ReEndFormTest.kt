package com.selios.reend.components.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndFormTest {

    @Test
    fun `submit state follows idle submitting success error`() {
        val state = ReEndFormState()

        assertTrue(state.submitState.isIdle)
        assertTrue(state.beginSubmit())
        assertTrue(state.submitState.isSubmitting)
        assertFalse(state.beginSubmit())
        assertEquals(ReEndFormSubmitStatus.Submitting, state.submitState.status)

        state.succeed()
        assertTrue(state.submitState.isSuccess)
        assertFalse(state.isDirty)

        state.fail("Server error.")
        assertTrue(state.submitState.isError)
        assertEquals("Server error.", state.submitState.errorMessage)
    }

    @Test
    fun `cancel submit returns to idle only while submitting`() {
        val state = ReEndFormState()
        state.cancelSubmit()
        assertTrue(state.submitState.isIdle)

        state.beginSubmit()
        state.cancelSubmit()
        assertTrue(state.submitState.isIdle)

        state.succeed()
        state.cancelSubmit()
        assertTrue(state.submitState.isSuccess)
    }

    @Test
    fun `edit marks dirty and clears the field error`() {
        val state = ReEndFormState()
        state.setError("email", "EMAIL is required.")

        state.setValue("email", "operator@endfield.dev")

        assertEquals("operator@endfield.dev", state.value("email"))
        assertNull(state.error("email"))
        assertTrue(state.isDirty)
    }

    @Test
    fun `repeating the same value does not dirty the form`() {
        val state = ReEndFormState(mapOf("name" to "Kira"))
        state.markSaved()

        state.setValue("name", "Kira")

        assertFalse(state.isDirty)
    }

    @Test
    fun `edit invalidates a previous submit result`() {
        val state = ReEndFormState()
        state.fail("Nope")
        state.setValue("query", "x")
        assertTrue(state.submitState.isIdle)

        state.succeed()
        state.setValue("query", "y")
        assertTrue(state.submitState.isIdle)
    }

    @Test
    fun `required field uses the canonical validation message`() {
        val field = ReEndFormField(id = "email", label = "EMAIL", required = true)

        assertEquals("EMAIL is required.", reEndFormFieldError(field, ""))
        assertEquals("EMAIL is required.", reEndFormFieldError(field, "   "))
        assertNull(reEndFormFieldError(field, "user@endfield.dev"))
    }

    @Test
    fun `optional empty field skips the custom validator`() {
        var validated = false
        val field = ReEndFormField(
            id = "nickname",
            validator = {
                validated = true
                "Invalid nickname."
            },
        )

        assertNull(reEndFormFieldError(field, ""))
        assertFalse(validated)
        assertEquals("Invalid nickname.", reEndFormFieldError(field, "a b"))
        assertTrue(validated)
    }

    @Test
    fun `custom validator runs for present values`() {
        val field = ReEndFormField(
            id = "handle",
            label = "HANDLE",
            validator = { value -> if (value.length < 3) "HANDLE is too short." else null },
        )

        assertEquals("HANDLE is too short.", reEndFormFieldError(field, "ki"))
        assertNull(reEndFormFieldError(field, "kira"))
    }

    @Test
    fun `form validation collects every invalid field`() {
        val fields = listOf(
            ReEndFormField("email", label = "EMAIL", required = true),
            ReEndFormField("handle", validator = { if (it.length < 3) "Too short." else null }),
            ReEndFormField("bio"),
        )

        val errors = reEndFormValidate(
            fields = fields,
            values = mapOf("email" to "", "handle" to "ki", "bio" to ""),
        )

        assertEquals(
            mapOf(
                "email" to "EMAIL is required.",
                "handle" to "Too short.",
            ),
            errors,
        )
    }

    @Test
    fun `canSubmit requires valid declared fields`() {
        val fields = listOf(ReEndFormField("email", label = "EMAIL", required = true))
        assertFalse(
            reEndFormCanSubmit(fields, emptyMap(), ReEndFormSubmitState.Idle),
        )
        assertTrue(
            reEndFormCanSubmit(
                fields,
                mapOf("email" to "user@endfield.dev"),
                ReEndFormSubmitState.Idle,
            ),
        )
        assertFalse(
            reEndFormCanSubmit(
                fields,
                mapOf("email" to "user@endfield.dev"),
                ReEndFormSubmitState.Submitting,
            ),
        )
        assertFalse(
            reEndFormCanSubmit(
                fields,
                mapOf("email" to "user@endfield.dev"),
                ReEndFormSubmitState.Idle,
                enabled = false,
            ),
        )
    }

    @Test
    fun `state validate replaces inline errors`() {
        val state = ReEndFormState()
        state.setError("stale", "Old error")
        val fields = listOf(
            ReEndFormField("email", required = true),
            ReEndFormField("name", required = true),
        )

        assertFalse(state.validate(fields))
        assertEquals(setOf("email", "name"), state.errors.keys)

        state.setValue("email", "a@b.c")
        state.setValue("name", "Kira")
        assertTrue(state.validate(fields))
        assertTrue(state.errors.isEmpty())
    }

    @Test
    fun `setValues merges values without resetting untouched fields`() {
        val state = ReEndFormState(mapOf("first" to "A", "second" to "B"))
        state.setErrors(mapOf("first" to "Bad"))

        state.setValues(mapOf("first" to "C", "second" to "B"))

        assertEquals("C", state.value("first"))
        assertEquals("B", state.value("second"))
        assertNull(state.error("first"))
        assertTrue(state.isDirty)
    }

    @Test
    fun `reset restores initial values and clears errors and submit`() {
        val state = ReEndFormState(mapOf("email" to "initial"))
        state.setValue("email", "changed")
        state.setError("email", "Invalid")
        state.fail("Nope")

        state.reset()

        assertEquals("initial", state.value("email"))
        assertTrue(state.errors.isEmpty())
        assertTrue(state.submitState.isIdle)
        assertFalse(state.isDirty)
    }

    @Test
    fun `reset accepts an explicit snapshot`() {
        val state = ReEndFormState(mapOf("email" to "initial"))
        state.reset(mapOf("email" to "fresh"))

        assertEquals("fresh", state.value("email"))
    }

    @Test
    fun `submit result failure keeps its message`() {
        assertEquals(
            ReEndFormSubmitResult.Failure("Try again."),
            ReEndFormSubmitResult.Failure("Try again."),
        )
        assertEquals(ReEndFormSubmitResult.Success, ReEndFormSubmitResult.Success)
    }
}
