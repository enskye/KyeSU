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

#ifndef __KSU_H_KERNEL_COMPAT
#define __KSU_H_KERNEL_COMPAT

/**
 * copy_from_user_retry(): try nofault copy first, then fall back to faulting copy
 * return: 0 on success
 */
static __always_inline long copy_from_user_retry(void *to, const void __user *from, unsigned long count)
{
	long ret = copy_from_user_nofault(to, from, count);
	if (likely(!ret))
		return ret;

	// we faulted! fallback to slow path
	return copy_from_user(to, from, count);
}
#define copy_from_user copy_from_user_retry

/**
 * memmove_user(): memmove user memory through a temp buffer
 * return: 0 on success
 */
static __always_inline long memmove_user(void __user *dst, const void __user *src, size_t count)
{
	char *buf __offstack_flags(count, GFP_KERNEL);
	if (!buf)
		return -ENOMEM;

	if (!!copy_from_user(buf, src, count))
		return -EFAULT;

	if (!!copy_to_user(dst, buf, count))
		return -EFAULT;

	return 0;
}

#ifdef TIF_SECCOMP
#define ksu_is_seccomp_enabled() test_thread_flag(TIF_SECCOMP)
#else
#define ksu_is_seccomp_enabled() (!!current->seccomp.mode)
#endif

#if defined(CONFIG_JUMP_LABEL)
#define KSU_CAN_USE_JUMP_LABEL

#endif

struct user_arg_ptr {
#ifdef CONFIG_COMPAT
	bool is_compat;
#endif
	union {
		const char __user *const __user *native;
#ifdef CONFIG_COMPAT
		const compat_uptr_t __user *compat;
#endif
	} ptr;
};

#ifndef untagged_addr
#ifdef CONFIG_ARM64
static __always_inline __s64 ksu_sign_extend64(__u64 value, int index)
{
	__u8 shift = 63 - index;
	return (__s64)(value << shift) >> shift;
}
#define untagged_addr(addr) ksu_sign_extend64((__u64)addr, 55)
#else
#define untagged_addr(addr) (addr)
#endif
#endif

#if !defined(CONFIG_EXT4_FS)
__weak void ext4_unregister_sysfs(struct super_block *sb)
{
	pr_info("%s: feature not implemented!\n", __func__);
}
#endif

#if LINUX_VERSION_CODE < KERNEL_VERSION (5, 16, 0)
static inline struct file *anon_inode_getfile_unqual(const char *name,
				const struct file_operations *fops,
				void *priv, int flags)
{
	// using a function rather than chained macros keeps type-checking
	return anon_inode_getfile(name, (void *)fops, priv, flags);
}
#define anon_inode_getfile(name, fops, priv, flags) anon_inode_getfile_unqual(name, fops, priv, flags)
#endif

#ifndef U16_MAX
#define	U16_MAX	((u16)(~0U))
#endif

#ifndef in_compat_syscall
#define in_compat_syscall() is_compat_task()
#endif

#endif // __KSU_H_KERNEL_COMPAT
