package ru.mmilkinn.lab3_chat.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import ru.mmilkinn.lab3_chat.ChatViewModel
import ru.mmilkinn.lab3_chat.R

class LoginFragment : Fragment() {
    private val viewModel: ChatViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_login, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val loginEditText = view.findViewById<EditText>(R.id.loginEditText)
        val passwordEditText = view.findViewById<EditText>(R.id.passwordEditText)
        val loginButton = view.findViewById<Button>(R.id.loginButton)
        val progressBar = view.findViewById<ProgressBar>(R.id.loginProgress)

        loginEditText.setText(viewModel.savedName())
        passwordEditText.setText(viewModel.savedPassword())

        loginButton.setOnClickListener {
            viewModel.login(
                loginEditText.text.toString(),
                passwordEditText.text.toString()
            )
        }

        viewModel.loginLoading.observe(viewLifecycleOwner) { loading ->
            progressBar.isVisible = loading
            loginButton.isEnabled = !loading
            loginEditText.isEnabled = !loading
            passwordEditText.isEnabled = !loading
        }
    }
}
