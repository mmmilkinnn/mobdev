package ru.mmilkinn.lab3_chat.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import coil.load
import ru.mmilkinn.lab3_chat.ChatViewModel
import ru.mmilkinn.lab3_chat.R
import ru.mmilkinn.lab3_chat.network.NetworkClient

class ImageFragment : Fragment() {
    private val viewModel: ChatViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_image, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val imageView = view.findViewById<ImageView>(R.id.fullImageView)
        val closeButton = view.findViewById<Button>(R.id.closeImageButton)

        closeButton.setOnClickListener {
            viewModel.closeImage()
        }

        viewModel.navigation.observe(viewLifecycleOwner) { state ->
            val link = state.imageLink
            if (link != null) {
                imageView.load(NetworkClient.imageUrl(link))
            }
        }
    }
}
