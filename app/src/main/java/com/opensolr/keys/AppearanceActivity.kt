package com.opensolr.keys

import android.app.Activity
import android.os.Bundle
import android.view.View

class AppearanceActivity : Activity() {

        override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)

                            Bars.underBars(window)
                                    setContentView(R.layout.activity_appearance)

                                            findViewById<View>(R.id.appearance_back)
                                                        .setOnClickListener {
                                                                            finish()
                                                        }
        }
}

                                                        }
        }
}