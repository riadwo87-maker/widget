package com.riadwo87.widget

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator

class ContactCarAppService : CarAppService() {
    override fun onCreateSession(): Session {
        return ContactCarSession()
    }

    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }
}

class ContactCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return ContactListScreen(carContext)
    }
}

class ContactListScreen(
    private val context: CarContext
) : Screen(context) {
    override fun onGetTemplate(): Template {
        val itemListBuilder = ItemList.Builder()
        itemListBuilder.setNoItemsMessage(context.getString(R.string.car_no_contacts))
        FavoriteContactStore(context).getAll().forEach { contact ->
            itemListBuilder.addItem(
                Row.Builder()
                    .setTitle(contact.displayName)
                    .addText(contact.phoneNumber)
                    .setOnClickListener { callContact(contact) }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setTitle(context.getString(R.string.app_name))
            .setSingleList(itemListBuilder.build())
            .build()
    }

    private fun callContact(contact: FavoriteContact) {
        val intent = Intent(
            Intent.ACTION_CALL,
            Uri.fromParts("tel", contact.phoneNumber, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: SecurityException) {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
