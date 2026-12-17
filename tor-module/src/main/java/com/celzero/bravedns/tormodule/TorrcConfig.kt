package com.celzero.bravedns.tormodule

import java.io.File
import java.io.FileWriter
import java.io.BufferedReader
import java.io.FileReader
import java.io.IOException

/**
 * Utilitas untuk membaca dan menulis berkas konfigurasi Tor (`torrc`).
 *
 * Berkas ini berada di modul terpisah agar konfigurasi torrc dapat dikelola
 * secara independen dan mudah direbase ke upstream guardianproject/tor-android.
 */
object TorrcConfig {

    /** Baca seluruh isi berkas torrc. Mengembalikan string kosong jika berkas tidak ada. */
    fun read(file: File): String {
        return if (!file.exists()) {
            ""
        } else {
            BufferedReader(FileReader(file)).use { reader ->
                reader.readText()
            }
        }
    }

    /** Tulis isi ke berkas torrc (diganti sepenuhnya). Buat direktori induk jika perlu. */
    fun write(file: File, content: String) {
        file.parentFile?.mkdirs()
        FileWriter(file).use { writer ->
            writer.write(content)
        }
    }

    /** Tambahkan satu baris konfigurasi ke akhir berkas torrc (dengan baris baru). */
    fun append(file: File, line: String) {
        file.parentFile?.mkdirs()
        FileWriter(file, true).use { writer ->
            writer.append(line)
            writer.append("\n")
        }
    }

    /** Hapus berkas torrc jika ada. */
    fun delete(file: File) {
        file.delete()
    }
}
