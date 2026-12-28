package com.lithub.android

import okhttp3.Call
import okhttp3.Callback
import okhttp3.EventListener
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.reflect.KClass

/**
 * Non-blocking [Call.Factory] that coalesces concurrent unauthenticated GET image requests for the
 * same normalized URL into a single upstream [Call]. Waiting followers register completion
 * callbacks on the leader's future without acquiring OkHttp Dispatcher threads or per-host slots.
 */
internal class InFlightImageCoalescerCallFactory(
    private val delegate: Call.Factory,
    private val followerTimeoutMs: Long = DEFAULT_FOLLOWER_TIMEOUT_MS,
) : Call.Factory {
    private val inFlight = ConcurrentHashMap<String, CompletableFuture<CoalescedImage?>>()

    internal fun inFlightCount(): Int = inFlight.size

    override fun newCall(request: Request): Call {
        if (request.method != "GET" || request.header("Authorization") != null) {
            return delegate.newCall(request)
        }
        val normalizedRequest = normalizeAvatarRequest(request)
        return CoalescingCall(
            factory = this,
            normalizedRequest = normalizedRequest,
            key = normalizedRequest.url.toString(),
        )
    }

    internal fun enqueueCall(
        call: CoalescingCall,
        callback: Callback,
    ) {
        if (call.isCanceled()) {
            call.deliverFailureOnce(callback, IOException(CANCELED_MESSAGE))
            return
        }
        val promise = CompletableFuture<CoalescedImage?>()
        val existing = inFlight.putIfAbsent(call.key, promise)
        if (existing == null) {
            enqueueLeader(call, promise, callback)
        } else {
            enqueueFollower(call, existing, callback)
        }
    }

    internal fun executeCall(call: CoalescingCall): Response {
        if (call.isCanceled()) {
            throw IOException(CANCELED_MESSAGE)
        }
        val promise = CompletableFuture<CoalescedImage?>()
        val existing = inFlight.putIfAbsent(call.key, promise)
        return if (existing == null) {
            executeLeader(call, promise)
        } else {
            executeFollower(call, existing)
        }
    }

    private fun enqueueLeader(
        coalescingCall: CoalescingCall,
        promise: CompletableFuture<CoalescedImage?>,
        callback: Callback,
    ) {
        val upstreamCall = delegate.newCall(coalescingCall.normalizedRequest)
        coalescingCall.setActiveDelegateCall(upstreamCall)
        if (coalescingCall.isCanceled()) {
            upstreamCall.cancel()
            completeAndRemove(inFlight, coalescingCall.key, promise)
            coalescingCall.deliverFailureOnce(callback, IOException(CANCELED_MESSAGE))
            return
        }
        upstreamCall.enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException,
                ) {
                    completeAndRemove(inFlight, coalescingCall.key, promise)
                    coalescingCall.deliverFailureOnce(callback, e)
                }

                override fun onResponse(
                    call: Call,
                    response: Response,
                ) {
                    try {
                        if (response.code == HTTP_OK) {
                            promise.complete(CoalescedImage.fromResponseIfSmall(response))
                        } else {
                            promise.complete(null)
                        }
                    } finally {
                        completeAndRemove(inFlight, coalescingCall.key, promise)
                    }
                    coalescingCall.deliverResponseOnce(callback, response)
                }
            },
        )
    }

    private fun enqueueFollower(
        call: CoalescingCall,
        existing: CompletableFuture<CoalescedImage?>,
        callback: Callback,
    ) {
        val resolved = AtomicBoolean(false)
        val timeoutTaskRef = AtomicReference<ScheduledFuture<*>?>(null)

        call.setFollowerCancelAction {
            timeoutTaskRef.getAndSet(null)?.cancel(false)
            if (resolved.compareAndSet(false, true)) {
                call.deliverFailureOnce(callback, IOException(CANCELED_MESSAGE))
            }
        }

        if (call.isCanceled()) {
            call.runFollowerCancelAction()
            return
        }

        if (followerTimeoutMs > 0L && !existing.isDone) {
            val task =
                timeoutScheduler.schedule(
                    {
                        call.clearFollowerCancelAction()
                        timeoutTaskRef.set(null)
                        if (resolved.compareAndSet(false, true)) {
                            resolveFollowerOutcome(call, shared = null, callback = callback)
                        }
                    },
                    followerTimeoutMs,
                    TimeUnit.MILLISECONDS,
                )
            timeoutTaskRef.set(task)
            if (resolved.get()) {
                timeoutTaskRef.getAndSet(null)?.cancel(false)
            }
        }

        existing.whenComplete { shared, _ ->
            call.clearFollowerCancelAction()
            timeoutTaskRef.getAndSet(null)?.cancel(false)
            if (resolved.compareAndSet(false, true)) {
                resolveFollowerOutcome(call, shared = shared, callback = callback)
            }
        }
    }

    private fun resolveFollowerOutcome(
        call: CoalescingCall,
        shared: CoalescedImage?,
        callback: Callback,
    ) {
        when {
            call.isCanceled() -> call.deliverFailureOnce(callback, IOException(CANCELED_MESSAGE))
            shared != null -> call.deliverResponseOnce(callback, shared.toResponse(call.normalizedRequest))
            else -> startFallbackEnqueue(call, callback)
        }
    }

    private fun startFallbackEnqueue(
        coalescingCall: CoalescingCall,
        callback: Callback,
    ) {
        val fallbackCall = delegate.newCall(coalescingCall.normalizedRequest)
        coalescingCall.setActiveDelegateCall(fallbackCall)
        if (coalescingCall.isCanceled()) {
            fallbackCall.cancel()
            coalescingCall.deliverFailureOnce(callback, IOException(CANCELED_MESSAGE))
            return
        }
        fallbackCall.enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException,
                ) {
                    coalescingCall.deliverFailureOnce(callback, e)
                }

                override fun onResponse(
                    call: Call,
                    response: Response,
                ) {
                    coalescingCall.deliverResponseOnce(callback, response)
                }
            },
        )
    }

    private fun executeLeader(
        call: CoalescingCall,
        promise: CompletableFuture<CoalescedImage?>,
    ): Response {
        val upstreamCall = delegate.newCall(call.normalizedRequest)
        call.setActiveDelegateCall(upstreamCall)
        if (call.isCanceled()) {
            upstreamCall.cancel()
            completeAndRemove(inFlight, call.key, promise)
            throw IOException(CANCELED_MESSAGE)
        }
        return try {
            val response = upstreamCall.execute()
            if (response.code == HTTP_OK) {
                promise.complete(CoalescedImage.fromResponseIfSmall(response))
            } else {
                promise.complete(null)
            }
            response
        } finally {
            completeAndRemove(inFlight, call.key, promise)
        }
    }

    private fun executeFollower(
        call: CoalescingCall,
        existing: CompletableFuture<CoalescedImage?>,
    ): Response {
        val waiter = CompletableFuture<CoalescedImage?>()
        call.setFollowerCancelAction { waiter.complete(null) }
        existing.whenComplete { result, _ -> waiter.complete(result) }
        val shared =
            if (call.isCanceled()) {
                call.clearFollowerCancelAction()
                null
            } else {
                awaitFollowerFuture(waiter, call, followerTimeoutMs)
            }
        if (call.isCanceled()) {
            throw IOException(CANCELED_MESSAGE)
        }
        return shared?.toResponse(call.normalizedRequest) ?: executeFallback(delegate, call)
    }

    internal class CoalescedImage(
        private val code: Int,
        private val message: String,
        private val protocol: Protocol,
        private val headers: Headers,
        private val bytes: ByteArray,
    ) {
        fun toResponse(request: Request): Response =
            Response
                .Builder()
                .request(request)
                .protocol(protocol)
                .code(code)
                .message(message)
                .headers(headers)
                .body(bytes.toResponseBody(headers["Content-Type"]?.toMediaTypeOrNull()))
                .build()

        companion object {
            fun fromResponseIfSmall(response: Response): CoalescedImage? =
                if (response.body.contentLength() <= MAX_SHARED_IMAGE_BYTES) {
                    try {
                        val bytes = response.peekBody((MAX_SHARED_IMAGE_BYTES + 1).toLong()).bytes()
                        if (bytes.size <= MAX_SHARED_IMAGE_BYTES) {
                            CoalescedImage(
                                code = response.code,
                                message = response.message,
                                protocol = response.protocol,
                                headers = response.headers,
                                bytes = bytes,
                            )
                        } else {
                            null
                        }
                    } catch (_: IOException) {
                        null
                    }
                } else {
                    null
                }
        }
    }

    // okhttp3.Call requires 13 interface overrides.
    @Suppress("TooManyFunctions")
    internal class CoalescingCall(
        private val factory: InFlightImageCoalescerCallFactory,
        internal val normalizedRequest: Request,
        internal val key: String,
    ) : Call {
        private val executed = AtomicBoolean(false)
        private val canceled = AtomicBoolean(false)
        private val callbackDelivered = AtomicBoolean(false)
        private val activeDelegateCall = AtomicReference<Call?>(null)
        private val followerCancelAction = AtomicReference<(() -> Unit)?>(null)
        private val callTimeout = Timeout()
        private val tags = ConcurrentHashMap<Class<*>, Any>()

        override fun request(): Request = normalizedRequest

        override fun execute(): Response {
            check(executed.compareAndSet(false, true)) { "Already Executed" }
            return factory.executeCall(this)
        }

        override fun enqueue(responseCallback: Callback) {
            check(executed.compareAndSet(false, true)) { "Already Executed" }
            factory.enqueueCall(this, responseCallback)
        }

        override fun cancel() {
            canceled.set(true)
            activeDelegateCall.get()?.cancel()
            runFollowerCancelAction()
        }

        override fun isExecuted(): Boolean = executed.get()

        override fun isCanceled(): Boolean = canceled.get()

        override fun timeout(): Timeout = activeDelegateCall.get()?.timeout() ?: callTimeout

        override fun clone(): Call = factory.newCall(normalizedRequest)

        override fun addEventListener(eventListener: EventListener) {
            activeDelegateCall.get()?.addEventListener(eventListener)
        }

        override fun <T : Any> tag(type: KClass<T>): T? = tag(type.java)

        override fun <T> tag(type: Class<out T>): T? {
            @Suppress("UNCHECKED_CAST")
            return (tags[type] as? T) ?: normalizedRequest.tag(type)
        }

        override fun <T : Any> tag(
            type: KClass<T>,
            computeIfAbsent: () -> T,
        ): T = tag(type.java, computeIfAbsent)

        override fun <T : Any> tag(
            type: Class<T>,
            computeIfAbsent: () -> T,
        ): T {
            @Suppress("UNCHECKED_CAST")
            return tags.computeIfAbsent(type) { computeIfAbsent() } as T
        }

        internal fun setActiveDelegateCall(call: Call) {
            activeDelegateCall.set(call)
        }

        internal fun setFollowerCancelAction(action: () -> Unit) {
            followerCancelAction.set(action)
        }

        internal fun clearFollowerCancelAction() {
            followerCancelAction.set(null)
        }

        internal fun runFollowerCancelAction() {
            followerCancelAction.getAndSet(null)?.invoke()
        }

        internal fun deliverResponseOnce(
            callback: Callback,
            response: Response,
        ) {
            if (callbackDelivered.compareAndSet(false, true)) {
                callback.onResponse(this, response)
            } else {
                response.close()
            }
        }

        internal fun deliverFailureOnce(
            callback: Callback,
            exception: IOException,
        ) {
            if (callbackDelivered.compareAndSet(false, true)) {
                callback.onFailure(this, exception)
            }
        }
    }

    internal companion object {
        private const val HTTP_OK = 200
        private const val CANCELED_MESSAGE = "Canceled"
        private const val AVATAR_HOST = "avatars.githubusercontent.com"
        private const val AVATAR_DEFAULT_SIZE = "160"
        private const val DEFAULT_FOLLOWER_TIMEOUT_MS = 20_000L
        internal const val MAX_SHARED_IMAGE_BYTES = 256 * 1024

        private val timeoutScheduler: ScheduledThreadPoolExecutor =
            ScheduledThreadPoolExecutor(1) { runnable ->
                Thread(runnable, "ImageCoalescerTimeout").apply { isDaemon = true }
            }.apply {
                removeOnCancelPolicy = true
            }

        internal fun normalizeAvatarRequest(request: Request): Request {
            val url = request.url
            val isUnparameterizedAvatar =
                request.method == "GET" &&
                    url.host == AVATAR_HOST &&
                    url.encodedPath.startsWith("/u/")
            val hasSizeParam = url.queryParameter("s") != null || url.queryParameter("size") != null
            return if (isUnparameterizedAvatar && !hasSizeParam) {
                val resizedUrl = url.newBuilder().addQueryParameter("s", AVATAR_DEFAULT_SIZE).build()
                request.newBuilder().url(resizedUrl).build()
            } else {
                request
            }
        }
    }
}

private fun executeFallback(
    delegate: Call.Factory,
    call: InFlightImageCoalescerCallFactory.CoalescingCall,
): Response {
    val fallbackCall = delegate.newCall(call.normalizedRequest)
    call.setActiveDelegateCall(fallbackCall)
    if (call.isCanceled()) {
        fallbackCall.cancel()
        throw IOException("Canceled")
    }
    return fallbackCall.execute()
}

private fun completeAndRemove(
    inFlight: ConcurrentHashMap<String, CompletableFuture<InFlightImageCoalescerCallFactory.CoalescedImage?>>,
    key: String,
    promise: CompletableFuture<InFlightImageCoalescerCallFactory.CoalescedImage?>,
) {
    promise.complete(null)
    inFlight.remove(key, promise)
}

private fun awaitFollowerFuture(
    waiter: CompletableFuture<InFlightImageCoalescerCallFactory.CoalescedImage?>,
    call: InFlightImageCoalescerCallFactory.CoalescingCall,
    followerTimeoutMs: Long,
): InFlightImageCoalescerCallFactory.CoalescedImage? =
    try {
        if (followerTimeoutMs > 0L) {
            waiter.get(followerTimeoutMs, TimeUnit.MILLISECONDS)
        } else {
            waiter.get()
        }
    } catch (_: InterruptedException) {
        Thread.currentThread().interrupt()
        null
    } catch (_: TimeoutException) {
        null
    } catch (_: ExecutionException) {
        null
    } finally {
        call.clearFollowerCancelAction()
    }
