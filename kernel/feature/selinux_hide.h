// SPDX-License-Identifier: GPL-2.0-only
/*
 * Copyright (C) 2026 \xx
 *
 * This file is a downstream extension and NOT affiliated, endorsed by,
 * or maintained by the official KernelSU developers.
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 2 as
 * published by the Free Software Foundation.
 *
 */

// selinux_hide's list, RCU-protected snapshots

#ifndef __KSU_H_SELINUX_HIDE
#define __KSU_H_SELINUX_HIDE

#include <linux/ctype.h>

void ksu_selinux_hide_init();
void ksu_selinux_hide_exit();

// enabled by default
static bool ksu_selinux_hide_enabled __read_mostly = true;
static struct page *ksu_fake_status_page __read_mostly = nullptr;

static __always_inline bool ksu_selinux_hide_active(void)
{
	if (unlikely(!ksu_selinux_hide_enabled))
		return false;

	// only hook when seccomp is enabled
	if (!ksu_is_seccomp_enabled())
		return false;

	// only appuid
	return current_uid().val >= 10000;
}

static int sepol_expected_argc(u32 cmd);

// flex array
struct ksu_hide_buf {
	size_t len;
	struct rcu_head rcu;
	char data[];
} __attribute__((aligned(sizeof(size_t))));

// types
// :type1:\0:type2:\0:type3:\0
static struct ksu_hide_buf *ksu_hide_type_list __read_mostly = nullptr;

// rules
// :src1:\0:tgt1:\0:src2:\0:tgt2:\0:src3:\0:tgt3:\0
static struct ksu_hide_buf *ksu_hide_rule_list __read_mostly = nullptr;

static DEFINE_MUTEX(selinux_hide_list_mutex);
static atomic64_t ksu_hide_list_generation = ATOMIC64_INIT(0);

// selinuxfs inode numbers, resolved at init; these defaults match the upstream
// enum order used by the target kernels.
static ino_t ksu_selinux_context_ino __read_mostly = 5;
static ino_t ksu_selinux_access_ino __read_mostly = 6;

// Readers walk the current snapshot under rcu_read_lock(); publishers swap the
// pointer and retire the old snapshot through kfree_rcu().
static inline void ksu_selinux_hide_free_buf(struct ksu_hide_buf *old_ptr)
{
	if (!old_ptr)
		return;

	kfree_rcu(old_ptr, rcu);
}

static __always_inline void ksu_hide_publish_buf(struct ksu_hide_buf **list, struct ksu_hide_buf *new_ptr)
{
	atomic64_inc_return(&ksu_hide_list_generation);
	struct ksu_hide_buf *old_ptr = __atomic_exchange_n(list, new_ptr, __ATOMIC_ACQ_REL);
	atomic64_inc_return(&ksu_hide_list_generation);
	ksu_selinux_hide_free_buf(old_ptr);
}

// Matches a stored ":token:" entry, including its terminating NUL.
//
// Same result as the former snprintf(tmp_buf, 64, ":%s:", token) followed by
// strcmp(entry, tmp_buf), without the stack buffer: the formatted string was
// capped at 63 characters, so longer tokens match the truncated prefix.
static __always_inline bool ksu_hide_token_eq(const char *entry, const char *token)
{
	size_t token_len = strlen(token);

	if (token_len > 61)
		return entry[0] == ':' && !strncmp(entry + 1, token, 62) &&
		       entry[63] == '\0';

	return entry[0] == ':' && !strncmp(entry + 1, token, token_len) &&
	       entry[token_len + 1] == ':' && entry[token_len + 2] == '\0';
}

static noinline void ksu_add_shit_to_list(u32 cmd, const char *args[])
{
	if (!args || !args[0])
		return;

	guarded_mutex_lock(&selinux_hide_list_mutex);

	int argc = sepol_expected_argc(cmd);

	if (cmd == KSU_SEPOLICY_CMD_TYPE || cmd == KSU_SEPOLICY_CMD_TYPE_ATTR || cmd == KSU_SEPOLICY_CMD_TYPE_STATE || cmd == KSU_SEPOLICY_CMD_ATTR) {
		
		const char *name = args[0];
		size_t needed_len = strlen(name) + 3; // :type:\0

		if (!ksu_hide_type_list)
			goto skip_type_dup_check;

		// anti duplicate
		size_t offset = 0;
		while (ksu_hide_type_list->len > offset) {
			const char *current_type = ksu_hide_type_list->data + offset;

			if (ksu_hide_token_eq(current_type, name))
				return;

			offset = offset + strlen(current_type) + 1;
		}

	skip_type_dup_check:;
		size_t old_len = (ksu_hide_type_list) ? ksu_hide_type_list->len : 0;
		size_t new_total_len = old_len + needed_len;

		struct ksu_hide_buf *new_ptr = kmalloc(sizeof(*new_ptr) + new_total_len, GFP_KERNEL | __GFP_NOFAIL);
		new_ptr->len = new_total_len;

		if (ksu_hide_type_list && old_len > 0)
			memcpy(new_ptr->data, ksu_hide_type_list->data, old_len);

		char *w_ptr = new_ptr->data + old_len;
		sprintf(w_ptr, ":%s:", name);

		ksu_hide_publish_buf(&ksu_hide_type_list, new_ptr);

		pr_info("selinux_hide: tracking type: %s\n", w_ptr);


	} else if (argc >= 2) {

		if (!args[1])
			return;

		const char *src = args[0];
		const char *tgt = args[1];

		size_t src_needed = strlen(src) + 3; // :src:\0
		size_t tgt_needed = strlen(tgt) + 3; // :tgt:\0
		size_t needed_len = src_needed + tgt_needed;

		if (!ksu_hide_rule_list)
			goto skip_rule_dup_check;

		// anti duplicate
		size_t offset = 0;
		while (ksu_hide_rule_list->len > offset) {
			const char *src_chk = ksu_hide_rule_list->data + offset;
			size_t src_sz = strlen(src_chk) + 1; // for \0

			const char *tgt_chk = src_chk + src_sz;
			size_t tgt_sz = strlen(tgt_chk) + 1; // for \0

			if (ksu_hide_token_eq(src_chk, src) && ksu_hide_token_eq(tgt_chk, tgt))
				return;

			offset = offset + src_sz + tgt_sz;
		}

	skip_rule_dup_check:;
		size_t old_len = (ksu_hide_rule_list) ? ksu_hide_rule_list->len : 0;
		size_t new_total_len = old_len + needed_len;

		struct ksu_hide_buf *new_ptr = kmalloc(sizeof(*new_ptr) + new_total_len, GFP_KERNEL | __GFP_NOFAIL);
		new_ptr->len = new_total_len;

		if (ksu_hide_rule_list && old_len > 0)
			memcpy(new_ptr->data, ksu_hide_rule_list->data, old_len);

		char *w_ptr_src = new_ptr->data + old_len;
		sprintf(w_ptr_src, ":%s:", src);

		char *w_ptr_tgt = w_ptr_src + strlen(w_ptr_src) + 1;
		sprintf(w_ptr_tgt, ":%s:", tgt);

		ksu_hide_publish_buf(&ksu_hide_rule_list, new_ptr);

		pr_info("selinux_hide: tracking rule: %s %s\n", w_ptr_src, w_ptr_tgt);

	}

	return;
}

/* Limit access requests to the two context fields consumed by SELinux. */
static char *ksu_selinux_access_contexts(char *buf, size_t *len)
{
	char *end = buf + *len;
	char *p = buf;

	while (p < end && isspace(*p))
		p++;
	char *start = p;

	while (p < end && *p && !isspace(*p))
		p++;
	if (p == start || p == end || !*p)
		return NULL;

	while (p < end && isspace(*p))
		p++;
	char *target = p;

	while (p < end && *p && !isspace(*p))
		p++;
	if (p == target || p == end || !*p)
		return NULL;

	*len = p - start;
	return start;
}

static bool ksu_should_destroy_context(const char *str, size_t limit)
{
	if (!str)
		return false;

	bool hidden = false;
	const struct ksu_hide_buf *type_buf;
	const struct ksu_hide_buf *rule_buf;
	const char *str2;

	rcu_read_lock();

	type_buf = rcu_dereference(ksu_hide_type_list);
	if (likely(type_buf)) {
		size_t offset = 0;
		while (type_buf->len > offset) {
			const char *current_entry = type_buf->data + offset;

			// Walk the entire snapshot for both matching and nonmatching types.
			hidden |= strnstr(str, current_entry, limit) != NULL;

			offset = offset + strlen(current_entry) + 1;
		}
	}

	// double strstr
	str2 = strnchr(str, limit, ' ');
	rule_buf = str2 ? rcu_dereference(ksu_hide_rule_list) : NULL;
	if (likely(rule_buf)) {
		size_t offset = 0;
		while (rule_buf->len > offset) {
			const char *src_rule = rule_buf->data + offset;
			size_t src_sz = strlen(src_rule) + 1;

			const char *tgt_rule = src_rule + src_sz;
			size_t tgt_sz = strlen(tgt_rule) + 1;
			bool src_hit = strnstr(str, src_rule, str2 - str) != NULL;
			bool tgt_hit = strnstr(str2, tgt_rule, limit - (str2 - str)) != NULL;

			// Same whole-snapshot walk as above: a hidden pair must cost
			// the same as a visible one.
			hidden |= src_hit & tgt_hit;

			offset = offset + src_sz + tgt_sz;
		}
	}

	rcu_read_unlock();
	return hidden;
}

// 255 * 4 + 2 * uintptr + 4 + 4, nbd.
static noinline void do_useless_alloc(void)
{
	volatile uint8_t s[4] __attribute__((uninitialized));
	volatile int n = (s[0] ?: 128) + (s[1] ?: 64) + (s[2] ?: 32) + (s[3] ?: 16);
	volatile char *stack = __builtin_alloca(n);
	volatile char *heap __zoffstack(4096 + n);

	memset_explicit(heap, s[0], 4096 + n);
	memset_explicit(stack, s[1], n);
}

#endif
