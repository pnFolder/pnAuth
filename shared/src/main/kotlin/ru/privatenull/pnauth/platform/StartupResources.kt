package ru.privatenull.pnauth.platform

/** Startup transfers ownership only after every service has initialized successfully. */
internal class StartupResources {
    private val resources = ArrayList<AutoCloseable>()

    fun <T : AutoCloseable> own(resource: T): T {
        resources.add(resource)
        return resource
    }

    fun forget(resource: AutoCloseable) {
        resources.removeAll { it === resource }
    }

    fun commit() {
        resources.clear()
    }

    fun rollback(failure: Throwable) {
        resources.asReversed().forEach { resource ->
            try {
                resource.close()
            } catch (closing: Throwable) {
                if (closing !== failure) failure.addSuppressed(closing)
            }
        }
        resources.clear()
    }
}
