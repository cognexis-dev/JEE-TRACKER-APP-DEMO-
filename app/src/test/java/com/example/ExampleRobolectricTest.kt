package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name and firebase auth configuration resources exist`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("JEE Tracker", context.getString(R.string.app_name))
    assert(context.getString(R.string.firestore_database_id).isNotBlank())
    assert(context.getString(R.string.default_web_client_id).endsWith(".apps.googleusercontent.com"))
  }
}
