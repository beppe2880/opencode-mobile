package com.selios.reend.foundation.content

/**
 * Catálogo canónico EN.
 *
 * Valores tomados de `ReEnd-components/src/locales/en/common.json` y
 * `ReEnd-components/src/locales/en/strategy.json` (`ai/10-content-strategy.md` §9).
 */
object ReEndCopyEn : ReEndCopy {

    override val language: ReEndLanguage = ReEndLanguage.English

    override val actions: ReEndActionCopy = ReEndActionCopy(
        loading = "LOADING",
        copy = "Copy",
        copied = "Copied!",
        retry = "Retry",
        cancel = "CANCEL",
        delete = "DELETE",
        close = "Close",
        search = "Search",
        previous = "Previous",
        next = "Next",
        reset = "Reset",
        clearFilter = "Clear filter",
        skipToMain = "Skip to main content",
        backToHome = "Back to Home",
        openDocs = "OPEN DOCS",
        goToDocs = "GO TO DOCS ◆",
        returnHome = "RETURN HOME ◆",
        submitReport = "SUBMIT REPORT",
        saveChanges = "SAVE CHANGES",
        deleteItem = "DELETE ITEM",
        deleteRecord = "DELETE RECORD",
        goBack = "GO BACK",
        viewDetails = "VIEW DETAILS",
        createProject = "CREATE PROJECT",
        deployPackage = "DEPLOY PACKAGE",
        externalLink = "↗ GITHUB",
    )

    override val navigation: ReEndNavigationCopy = ReEndNavigationCopy(
        home = "HOME",
        docs = "DOCS",
        blog = "BLOG",
        about = "ABOUT",
        components = "COMPONENTS",
        tokens = "TOKENS",
        patterns = "PATTERNS",
        github = "GITHUB",
    )

    override val errors: ReEndErrorCopy = ReEndErrorCopy(
        requiredTemplate = "[FIELD] is required.",
        invalidEmail = "Enter a valid email address.",
        passwordTooShort = "Password must be at least 8 characters.",
        rateLimitedTemplate = "Too many requests. Try again in [X] seconds.",
        networkError = "Connection lost. Check your network status.",
        serverError = "System malfunction. Our team has been notified.",
        permissionDenied = "Access restricted. Insufficient clearance level.",
        fileTooLargeTemplate = "File exceeds the [X] MB limit. Compress or choose a smaller file.",
        notFound = "Target not located. Verify the ID and try again.",
        mismatch = "Confirmation does not match. Re-enter to verify.",
        operationFailed = "Operation failed. Retry.",
        sessionExpired = "Session expired. Re-authenticate.",
        sectionError = "Something went wrong rendering this section.",
        notFoundLabel = "EF-SYS // ERROR",
        notFoundTitle = "404",
        notFoundDescription = "Route not found",
    )

    override val placeholders: ReEndPlaceholderCopy = ReEndPlaceholderCopy(
        email = ReEndPlaceholderFieldCopy(
            label = "EMAIL",
            placeholder = "endministrator@endfield.icu",
        ),
        username = ReEndPlaceholderFieldCopy(
            label = "USERNAME",
            placeholder = "Enter your callsign...",
        ),
        password = ReEndPlaceholderFieldCopy(
            label = "PASSWORD",
            placeholder = "••••••••",
        ),
        search = ReEndPlaceholderFieldCopy(
            label = "SEARCH",
            placeholder = "Search documentation...",
        ),
        url = ReEndPlaceholderFieldCopy(
            label = "URL",
            placeholder = "https://example.com",
        ),
        message = ReEndPlaceholderFieldCopy(
            label = "MESSAGE",
            placeholder = "Type your message here...",
        ),
        code = ReEndPlaceholderFieldCopy(
            label = "CODE",
            placeholder = "// Enter code here...",
        ),
        file = ReEndPlaceholderFieldCopy(
            label = "FILE",
            placeholder = "Drag files here or click to upload",
        ),
        date = ReEndPlaceholderFieldCopy(
            label = "DATE",
            placeholder = "YYYY.MM.DD",
        ),
        tags = ReEndPlaceholderFieldCopy(
            label = "TAGS",
            placeholder = "Add tag...",
        ),
        searchComponents = "Search components...",
        filter = "Filter...",
    )

    override val voice: ReEndVoiceCopy = ReEndVoiceCopy(
        hero = "SYSTEMATIZE YOUR WORKFLOW.",
        error = "Connection lost. Check your network.",
        success = "Operation complete.",
        warning = "Maintenance scheduled. Save your work.",
        cta = "INITIALIZE DEPLOYMENT",
        user = "Endministrator",
        system = "Endfield System",
        systemShort = "EF-SYS",
        operations = listOf("Deploy", "Execute", "Initialize", "Scan"),
    )

    override val relative: ReEndRelativeCopy = ReEndRelativeCopy(
        justNow = "just now",
        minuteAgo = "1 minute ago",
        minutesAgo = "[X] minutes ago",
        hourAgo = "1 hour ago",
        hoursAgo = "[X] hours ago",
        dayAgo = "1 day ago",
        daysAgo = "[X] days ago",
        weekAgo = "1 week ago",
        weeksAgo = "[X] weeks ago",
        monthAgo = "1 month ago",
        monthsAgo = "[X] months ago",
        yearAgo = "1 year ago",
        yearsAgo = "[X] years ago",
    )
}
