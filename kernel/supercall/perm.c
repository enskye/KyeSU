#include "avc.h"

bool only_manager(void)
{
	return is_manager();
}

bool only_root(void)
{
	return current_uid().val == 0;
}

bool root_with_load_policy_perm(void)
{
	if (!only_root())
		return false;

#ifdef MODULE
	/* Android GKI does not export avc_has_perm to modules. */
	typeof(&avc_has_perm) check_perm =
		(typeof(&avc_has_perm))find_kernel_symbol_exact("avc_has_perm");
	if (!check_perm)
		return false;
#else
	typeof(&avc_has_perm) check_perm = avc_has_perm;
#endif

#ifdef KSU_COMPAT_HAS_CURRENT_SID
	u32 sid = current_sid();
#else
#if LINUX_VERSION_CODE < KERNEL_VERSION(6, 18, 0)
	const struct task_security_struct *tsec = selinux_cred(current_cred());
#else
	const struct cred_security_struct *tsec = selinux_cred(current_cred());
#endif
	if (!tsec)
		return false;
	u32 sid = tsec->sid;
#endif

	return check_perm(
#if LINUX_VERSION_CODE < KERNEL_VERSION(6, 4, 0) && defined(KSU_COMPAT_HAS_SELINUX_STATE)
		&selinux_state,
#endif
		sid, SECINITSID_SECURITY, SECCLASS_SECURITY, SECURITY__LOAD_POLICY, NULL) == 0;
}

bool manager_or_root(void)
{
	return current_uid().val == 0 || is_manager();
}

bool always_allow(void)
{
	return true;
}

bool allowed_for_su(void)
{
	return is_manager() || ksu_is_allow_uid_for_current(current_uid().val);

}
