package com.futbolencasa.tv.web

sealed class WebError {
    data class Network(val errorCode: Int) : WebError()
    data class Http(val statusCode: Int) : WebError()
    data object Ssl : WebError()
    data object InvalidUrl : WebError()
}
