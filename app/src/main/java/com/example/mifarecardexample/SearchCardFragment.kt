package com.example.mifarecardexample

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.mifarecardexample.databinding.FragmentSearchCardBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class SearchCardFragment : BottomSheetDialogFragment() {

    private lateinit var binding: FragmentSearchCardBinding

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentSearchCardBinding.inflate(inflater, container, false)
        return binding.root
    }
}