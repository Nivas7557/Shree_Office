package shree.office.core

object NativeEngine {
    init {
        System.loadLibrary("omnioffice_engine")
    }

    external fun analyzeText(text: String): IntArray
    external fun transformCase(text: String, mode: Int): String
    external fun fastReplaceAll(text: String, find: String, replace: String): String
}
