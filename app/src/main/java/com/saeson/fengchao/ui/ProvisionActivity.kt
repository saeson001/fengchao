package com.saeson.fengchao.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.saeson.fengchao.R
import com.saeson.fengchao.data.Api
import com.saeson.fengchao.data.ProvisionResult

class ProvisionActivity : AppCompatActivity() {

    private var lastLink: String = ""
    private var lastName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_provision)

        val etName = findViewById<EditText>(R.id.et_pv_name)
        val etPassword = findViewById<EditText>(R.id.et_pv_password)
        val etTraffic = findViewById<EditText>(R.id.et_pv_traffic)
        val etExpiry = findViewById<EditText>(R.id.et_pv_expiry)
        val btnSubmit = findViewById<Button>(R.id.btn_pv_submit)
        val tvStatus = findViewById<TextView>(R.id.tv_pv_status)

        btnSubmit.setOnClickListener {
            val name = etName.text.toString().trim()
            val password = etPassword.text.toString()
            val trafficText = etTraffic.text.toString().trim()
            val expiryText = etExpiry.text.toString().trim()

            if (name.isEmpty()) {
                showStatus("请填写用户名")
                return@setOnClickListener
            }
            if (name.contains(" ") || name.contains("@") || name.contains("/")
                || name.contains("\"") || name.contains("'")
            ) {
                showStatus("用户名不能包含空格或 @ / 引号等字符")
                return@setOnClickListener
            }
            if (password.length < 8) {
                showStatus("密码必填，至少8位")
                return@setOnClickListener
            }
            val trafficGb = trafficText.toDoubleOrNull()
            if (trafficGb == null || trafficGb <= 0) {
                showStatus("流量上限必须是大于 0 的数字（GB）")
                return@setOnClickListener
            }
            val expiryDays = expiryText.toIntOrNull()
            if (expiryDays == null || expiryDays < 0) {
                showStatus("有效期必须是整数天数（0 = 永不过期）")
                return@setOnClickListener
            }

            showStatus("正在所有面板建户并生成订阅，约 5-15 秒…")
            btnSubmit.isEnabled = false
            Api.provisionUser(name, password, trafficGb, expiryDays) { r ->
                btnSubmit.isEnabled = true
                if (r.ok) {
                    val d = Api.gson.fromJson(r.body, ProvisionResult::class.java)
                    showResult(d)
                } else {
                    val sb = StringBuilder(r.errMsg("开通失败"))
                    if (!r.errMsg("").isNullOrEmpty() && r.json()?.get("errors")?.isJsonArray == true) {
                        for (e in r.json()!!.get("errors").asJsonArray) {
                            sb.append("\n- ").append(e.asString)
                        }
                    }
                    showStatus(sb.toString())
                }
            }
        }

        findViewById<Button>(R.id.btn_pv_copy).setOnClickListener { copyLink() }
        findViewById<Button>(R.id.btn_pv_share).setOnClickListener { shareLink() }
    }

    private fun showStatus(msg: String) {
        val tvStatus = findViewById<TextView>(R.id.tv_pv_status)
        tvStatus.text = msg
        tvStatus.visibility = TextView.VISIBLE
        findViewById<LinearLayout>(R.id.pv_result).visibility = LinearLayout.GONE
    }

    private fun showResult(d: ProvisionResult) {
        val tvStatus = findViewById<TextView>(R.id.tv_pv_status)
        tvStatus.visibility = TextView.GONE
        lastLink = d.link
        lastName = d.token

        findViewById<LinearLayout>(R.id.pv_result).visibility = LinearLayout.VISIBLE
        findViewById<TextView>(R.id.tv_pv_link).text = d.link

        val sb = StringBuilder()
        sb.append("节点数：").append(d.node_count)
        if (d.panels.isNotEmpty()) {
            sb.append("\n已建户面板：")
            for (p in d.panels) {
                sb.append("\n- ").append(p.inbound.ifBlank { p.panel })
                if (p.port > 0) sb.append(" (").append(p.port).append(")")
            }
        }
        if (d.errors.isNotEmpty()) {
            sb.append("\n部分告警：")
            for (e in d.errors) sb.append("\n- ").append(e)
        }
        findViewById<TextView>(R.id.tv_pv_detail).text = sb.toString()
        Toast.makeText(this, "开通成功：${d.node_count} 节点", Toast.LENGTH_LONG).show()
    }

    private fun copyLink() {
        if (lastLink.isBlank()) return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("sub_url", lastLink))
        Toast.makeText(this, "订阅链接已复制", Toast.LENGTH_SHORT).show()
    }

    private fun shareLink() {
        if (lastLink.isBlank()) return
        val text = "$lastName 订阅：$lastLink"
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(i, "分享订阅"))
    }
}
