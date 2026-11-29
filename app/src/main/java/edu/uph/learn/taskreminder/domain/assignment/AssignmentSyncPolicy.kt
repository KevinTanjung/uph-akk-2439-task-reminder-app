package edu.uph.learn.taskreminder.domain.assignment

import edu.uph.learn.taskreminder.data.assignment.Assignment

object AssignmentSyncPolicy {
    // shortcut: device timestamps resolve edits; use server revisions if clock skew becomes a problem.
    fun winner(local: Assignment, remote: Assignment?): Assignment = when {
        remote == null -> local
        remote.isDeleted -> remote
        local.isDeleted -> local.copy(updatedAt = maxOf(local.updatedAt, remote.updatedAt + 1))
        remote.updatedAt >= local.updatedAt -> remote
        else -> local
    }
}
