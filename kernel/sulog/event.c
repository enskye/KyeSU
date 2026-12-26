#define KSU_SULOG_MAX_QUEUED 256U
#define KSU_SULOG_MAX_PAYLOAD_LEN 2048U
#define KSU_SULOG_MAX_ARG_STRINGS 0x7FFFFFFF
#define KSU_SULOG_MAX_ARG_CHUNK 256U
#define KSU_SULOG_MAX_FILENAME_LEN 256U

static struct ksu_event_queue sulog_queue;

static struct user_arg_ptr ksu_sulog_user_argv(const char __user *const __user *argv_user)
{
	struct user_arg_ptr argv;

#ifdef CONFIG_COMPAT
	if (unlikely(in_compat_syscall())) {
		argv.is_compat = true;
		argv.ptr.compat = (const compat_uptr_t __user *)argv_user;
		return argv;
	}

	argv.is_compat = false;
#endif
	argv.ptr.native = argv_user;
	return argv;
}

static const char __user *ksu_sulog_get_user_arg_ptr(struct user_arg_ptr argv, int nr)
{
	const char __user *native;

#ifdef CONFIG_COMPAT
	if (unlikely(argv.is_compat)) {
		compat_uptr_t compat;

		if (get_user(compat, argv.ptr.compat + nr))
			return ERR_PTR(-EFAULT);

		return compat_ptr(compat);
	}
#endif

	if (get_user(native, argv.ptr.native + nr))
		return ERR_PTR(-EFAULT);

	return native;
}

static void ksu_sulog_fill_task_info(struct ksu_sulog_event *event, __u16 event_type, int retval)
{
	event->version = KSU_SULOG_EVENT_VERSION;
	event->event_type = event_type;
	event->retval = retval;
	event->pid = task_pid_nr(current);
	event->tgid = task_tgid_nr(current);
	event->ppid = task_ppid_nr(current);
	event->uid = current_uid().val;
	event->euid = current_euid().val;
	get_task_comm(event->comm, current);
}

static __u32 ksu_sulog_copy_empty_string(char *dst)
{
	dst[0] = '\0';
	return 1;
}

static __u32 ksu_sulog_copy_filename(const char __user *filename_user, char *dst, __u32 dst_len)
{
	long ret;

	if (!dst_len)
		return 0;

	if (!filename_user)
		return ksu_sulog_copy_empty_string(dst);

	ret = strncpy_from_user_nofault(dst, (const void __user *)untagged_addr((unsigned long)filename_user), dst_len);
	if (ret <= 0)
		return ksu_sulog_copy_empty_string(dst);

	if (ret >= dst_len) {
		dst[dst_len - 1] = '\0';
		return dst_len;
	}

	return ret + 1;
}

static __u32 ksu_sulog_flatten_argv(const char __user *const __user *argv_user, char *dst, __u32 dst_len)
{
	struct user_arg_ptr argv = ksu_sulog_user_argv(argv_user);
	char arg[KSU_SULOG_MAX_ARG_CHUNK];
	__u32 used = 0;
	int i;

	if (!dst_len)
		return 0;

	if (!argv_user)
		return ksu_sulog_copy_empty_string(dst);

	for (i = 0; i < KSU_SULOG_MAX_ARG_STRINGS; i++) {
		const char __user *arg_user;
		long copied;
		size_t arg_len;

		if (fatal_signal_pending(current))
			break;

		arg_user = ksu_sulog_get_user_arg_ptr(argv, i);
		if (!arg_user)
			break;
		if (IS_ERR(arg_user))
			return ksu_sulog_copy_empty_string(dst);

		copied =
			strncpy_from_user_nofault(arg, (const void __user *)untagged_addr((unsigned long)arg_user), sizeof(arg));
		if (copied <= 0)
			return ksu_sulog_copy_empty_string(dst);

		if (copied >= sizeof(arg))
			arg[sizeof(arg) - 1] = '\0';

		arg_len = strnlen(arg, sizeof(arg));
		if (!arg_len)
			continue;

		if (used && used < dst_len - 1)
			dst[used++] = ' ';

		if (used >= dst_len - 1)
			break;

		arg_len = min_t(size_t, arg_len, dst_len - used - 1);
		memcpy(dst + used, arg, arg_len);
		used += arg_len;

		if (used >= dst_len - 1)
			break;
	}

	dst[used] = '\0';
	return used + 1;
}

static noinline void ksu_sulog_emit_exec(__u16 event_type, const char *kernel_filename,
		const char __user *filename_user, const char __user *const __user *argv_user)
{
	struct ksu_sulog_event *event;
	__u32 payload_len, filename_len, argv_len, remaining;
	char *filename_buf, *argv_buf;

	if (!ksu_sulog_is_enabled())
		return;

	event = kzalloc(KSU_SULOG_MAX_PAYLOAD_LEN, GFP_KERNEL);
	if (!event)
		goto out_drop;

	ksu_sulog_fill_task_info(event, event_type, 0);

	remaining = KSU_SULOG_MAX_PAYLOAD_LEN - sizeof(*event);
	filename_buf = (char *)(event + 1);
	if (!kernel_filename) {
		filename_len = ksu_sulog_copy_filename(filename_user, filename_buf, min(remaining, KSU_SULOG_MAX_FILENAME_LEN));
		if (!filename_len)
			goto out_free_payload;
	} else {
		__u32 max_filename_len = min(remaining, KSU_SULOG_MAX_FILENAME_LEN);
		ssize_t copied = strscpy(filename_buf, kernel_filename, max_filename_len);

		filename_len = copied < 0 ? max_filename_len : (__u32)copied + 1;
	}

	remaining -= filename_len;
	argv_buf = filename_buf + filename_len;
	argv_len = ksu_sulog_flatten_argv(argv_user, argv_buf, remaining);
	if (!argv_len)
		goto out_free_payload;

	event->filename_len = filename_len;
	event->argv_len = argv_len;

	if (check_add_overflow((__u32)sizeof(*event), filename_len, &payload_len) ||
		check_add_overflow(payload_len, argv_len, &payload_len))
		goto out_free_payload;

	ksu_event_queue_push(&sulog_queue, event_type, 0, event, payload_len, GFP_KERNEL);
	kfree(event);
	return;

out_free_payload:
	kfree(event);
out_drop:
	ksu_event_queue_drop(&sulog_queue);
}

int __init ksu_sulog_events_init(void)
{
	ksu_event_queue_init(&sulog_queue, KSU_SULOG_MAX_QUEUED, KSU_SULOG_MAX_PAYLOAD_LEN);
	return 0;
}

void __exit ksu_sulog_events_exit(void)
{
	ksu_event_queue_destroy(&sulog_queue);
}

static noinline void ksu_sulog_queue_grant_root(int retval, __u32 uid, __u32 euid, gfp_t gfp)
{
	/* The wire format includes two empty NUL-terminated strings. */
	struct {
		struct ksu_sulog_event event;
		char filename;
		char argv;
	} __packed record = { 0 };

	static_assert(sizeof(record) == sizeof(record.event) + 2);

	ksu_sulog_fill_task_info(&record.event, KSU_SULOG_EVENT_IOCTL_GRANT_ROOT, retval);
	record.event.uid = uid;
	record.event.euid = euid;
	record.event.filename_len = 1;
	record.event.argv_len = 1;
	ksu_event_queue_push(&sulog_queue, record.event.event_type, 0, &record, sizeof(record), gfp);
}

int ksu_sulog_emit_grant_root(int retval, __u32 uid, __u32 euid, gfp_t gfp)
{
	if (ksu_sulog_is_enabled())
		ksu_sulog_queue_grant_root(retval, uid, euid, gfp);
	return 0;
}

struct ksu_event_queue *ksu_sulog_get_queue(void)
{
	return &sulog_queue;
}
