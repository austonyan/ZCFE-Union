package com.union.campus

import com.union.campus.data.remote.electric.ElectricClient
import com.union.campus.data.remote.electric.oneShotElectricBody
import okhttp3.FormBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test

class ElectricWritePolicyTest {
    @Test fun writesDisableConnectionRetryAndRedirectsAndUseOneShotBody() {
        // Client construction never performs I/O. This checks the actual production write transport.
        val client = ElectricClient().writeClient
        assertFalse(client.retryOnConnectionFailure)
        assertFalse(client.followRedirects)
        assertFalse(client.followSslRedirects)
        val form = FormBody.Builder().add("param", "fixture").build()
        val once = oneShotElectricBody(form)
        assertTrue(once.isOneShot())
        assertEquals(form.contentType(), once.contentType())
        assertEquals(form.contentLength(), once.contentLength())
        val expected = Buffer().also(form::writeTo).readUtf8()
        assertEquals(expected, Buffer().also(once::writeTo).readUtf8())
    }
}
