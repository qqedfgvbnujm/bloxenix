package com.bloxenix.player.ui.studio.editor

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.ui.custom.CustomMenuDialog

class FileTreeAdapter(
    private var flatNodes: List<Pair<FileTreeNode, Int>>,
    private val onNodeClick: (FileTreeNode) -> Unit,
    private val onContextAction: (FileTreeNode, String) -> Unit
) : RecyclerView.Adapter<FileTreeAdapter.NodeViewHolder>() {

    inner class NodeViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.ivFileTreeIcon)
        val name: TextView = view.findViewById(R.id.tvFileTreeName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NodeViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_file_tree_node, parent, false)
        return NodeViewHolder(view)
    }

    override fun onBindViewHolder(holder: NodeViewHolder, position: Int) {
        val (node, depth) = flatNodes[position]
        holder.name.text = node.name
        holder.itemView.setPadding(depth * 24, 8, 8, 8)
        holder.icon.setImageResource(
            if (node.isFolder) R.drawable.ic_tool_move else R.drawable.ic_tool_script
        )

        holder.itemView.setOnClickListener { onNodeClick(node) }
        holder.itemView.setOnLongClickListener { anchor ->
            val context = anchor.context
            val options = listOf(
                "Copy" to { onContextAction(node, "copy") },
                "Cut" to { onContextAction(node, "cut") },
                "Paste" to { onContextAction(node, "paste") },
                "Rename" to { onContextAction(node, "rename") },
                "Delete" to { onContextAction(node, "delete") }
            )
            CustomMenuDialog(context, node.name, options).show()
            true
        }
    }

    override fun getItemCount(): Int = flatNodes.size

    companion object {
        fun flatten(root: FileTreeNode, depth: Int = 0): List<Pair<FileTreeNode, Int>> {
            val result = mutableListOf<Pair<FileTreeNode, Int>>()
            for (child in root.children) {
                result.add(child to depth)
                if (child.isFolder) result.addAll(flatten(child, depth + 1))
            }
            return result
        }
    }
}