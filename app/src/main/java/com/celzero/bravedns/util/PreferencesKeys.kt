package com.celzero.bravedns.util

object PreferencesKeys {
    // Tor settings keys
    const val TOR_ENABLED = "tor_enabled"
    const val TOR_SOCKS_PORT = "tor_socks_port"
    const val TOR_DNS_PORT = "tor_dns_port"
    const val TOR_TRANS_PORT = "tor_trans_port"
    const val TOR_CONTROL_PORT = "tor_control_port"
    const val TOR_USE_BRIDGES = "tor_use_bridges"
    const val TOR_BRIDGE_TYPE = "tor_bridge_type"
    const val TOR_CUSTOM_BRIDGES = "tor_custom_bridges"
    const val TOR_USE_DEFAULT_BRIDGES = "tor_use_default_bridges"
    const val TOR_FAKE_SNI = "tor_fake_sni"
    const val TOR_ENABLE_FAKE_SNI = "tor_enable_fake_sni"
    const val TOR_DORMANT_CLIENT_TIMEOUT = "tor_dormant_client_timeout"
    const val TOR_MAX_CIRCUIT_DIRTINESS = "tor_max_circuit_dirtiness"
    const val TOR_CIRCUIT_BUILD_TIMEOUT = "tor_circuit_build_timeout"
    const val TOR_LEARN_CIRCUIT_BUILD_TIMEOUT = "tor_learn_circuit_build_timeout"
    const val TOR_USE_ENTRY_GUARDS = "tor_use_entry_guards"
    const val TOR_NUM_ENTRY_GUARDS = "tor_num_entry_guards"
    const val TOR_GUARD_LIFETIME = "tor_guard_lifetime"
    const val TOR_SAFE_LOGGING = "tor_safe_logging"
    const val TOR_LOG_LEVEL = "tor_log_level"
    const val TOR_AVOID_DISK_WRITES = "tor_avoid_disk_writes"
    const val TOR_DISABLE_NETWORK = "tor_disable_network"
    const val TOR_CLIENT_ONLY = "tor_client_only"
    const val TOR_SCHEDULERS_VANILLA = "tor_schedulers_vanilla"
    const val TOR_IPV6_ENABLED = "tor_ipv6_enabled"
    const val TOR_PREFER_IPV6 = "tor_prefer_ipv6"
    const val TOR_EXIT_NODES = "tor_exit_nodes"
    const val TOR_EXCLUDE_NODES = "tor_exclude_nodes"
    const val TOR_STRICT_NODES = "tor_strict_nodes"
    const val TOR_ALLOW_SINGLE_HOP = "tor_allow_single_hop"
    const val TOR_ALLOW_NON_EXIT = "tor_allow_non_exit"
    const val TOR_ENFORCE_DISTINCT_SUBNETS = "tor_enforce_distinct_subnets"
    const val TOR_NEW_CIRCUIT_PERIOD = "tor_new_circuit_period"
    const val TOR_MAX_CLIENT_CIRCUITS = "tor_max_client_circuits"
    const val TOR_PATHS_NEEDED = "tor_paths_needed"
    const val TOR_DISABLE_ALL_SWAP = "tor_disable_all_swap"
    const val TOR_HARDWARE_ACCEL = "tor_hardware_accel"
    const val TOR_OBFSPROXY_PATH = "tor_obfsproxy_path"
    const val TOR_WEBTUNNEL_PATH = "tor_webtunnel_path"
    const val TOR_SNOWFLAKE_PATH = "tor_snowflake_path"
    const val TOR_MEEK_PATH = "tor_meek_path"
    const val TOR_CONJURE_PATH = "tor_conjure_path"
    const val TOR_FAKE_SNI_HOSTS = "tor_fake_sni_hosts"

    // Other keys (from PersistentState)
    const val BRAVE_MODE = "brave_mode"
    const val BACKGROUND_MODE = "background_mode"
    const val LOCAL_BLOCK_LIST = "enable_local_list"
    const val LOCAL_BLOCK_LIST_STAMP = "local_block_list_stamp"
    const val LOCAL_BLOCK_LIST_UPDATE = "local_block_list_downloaded_time"
    const val PROXY_TYPE = "proxy_proxytype"
    const val CUSTOM_SOCKS5_ENABLED = "proxy_custom_socks5_enabled"
    const val NETWORK = "add_all_networks_to_vpn"
    const val NOTIFICATION_ACTION = "notification_action"
    const val DNS_CHANGE = "connected_dns_name"
    const val INTERNET_PROTOCOL = "internet_protocol"
    const val PROTOCOL_TRANSLATION = "protocol_translation"
    const val DEFAULT_DNS_SERVER = "default_dns_query"
    const val PCAP_MODE = "pcap_mode"
    const val PCAP_FILE_PATH = "pcap_file_path"
    const val PCAP_START_TIME = "pcap_start_time"
    const val REMOTE_BLOCKLIST_UPDATE = "remote_block_list_downloaded_time"
    const val DNS_ALG = "dns_alg"
    const val APP_VERSION = "app_version"
    const val PRIVATE_IPS = "private_ips"
    const val RETHINK_IN_RETHINK = "route_rethink_in_rethink"
    const val PREVENT_DNS_LEAKS = "prevent_dns_leaks"
    const val CONNECTIVITY_CHECKS = "connectivity_check"
    const val NOTIFICATION_PERMISSION = "notification_permission_request"
    const val EXCLUDE_APPS_IN_PROXY = "exclude_apps_in_proxy"
    const val BIOMETRIC_AUTH = "biometric_authentication"
    const val ANTI_CENSORSHIP_TYPE = "dial_strategy"
    const val RETRY_STRATEGY = "retry_strategy"
    const val ENDPOINT_INDEPENDENCE = "endpoint_independence"
    const val TCP_KEEP_ALIVE = "tcp_keep_alive"
    const val USE_SYSTEM_DNS_FOR_UNDELEGATED_DOMAINS = "use_system_dns_for_undelegated_domains"
    const val NETWORK_ENGINE_EXPERIMENTAL = "network_engine_experimental"
    const val USE_RPN = "rpn_state"
    const val RPN_MODE = "rpn_mode"
    const val DIAL_TIMEOUT_SEC = "dial_timeout_sec"
    const val AUTO_DIALS_PARALLEL = "auto_dials_parallel"
    const val STALL_ON_NO_NETWORK = "fail_open_on_no_network"
    const val TUN_NETWORK_POLICY = "tun_network_handling_policy"
    const val USE_MAX_MTU = "use_max_mtu"
    const val ALLOW_BYPASS = "allow_bypass"

    // SE Proxy for Anti-Censorship
    const val AUTO_PROXY_ENABLED = "auto_proxy_enabled"

    // Custom LAN IP settings for VPN tunnel
    const val CUSTOM_LAN_MODE_IPS_CHANGED = "custom_lan_mode_ip_changed"

    // RPN server-side DNS mode (0=Default, 1=AntiAd, 2=Parental, 3=Security)
    const val RPN_DNS_URL = "rpn_dns_mode"

    // CSV of DnsMode.tunType values selected in the multi-select DNS filter UI
    const val RPN_DNS_TUN_TYPES = "rpn_dns_tun_types"

    // -1 = no override; other values = ProtoTranslationMode.id override
    const val ADV_SETTINGS_FORCE_PT_MODE_ID = "adv_setting_force_pt_mode_id"

    const val FLOOD_WIREGUARD = "flood_wireguard"

    const val SOCKET_BUFFER_SIZE_BYTES = "socket_buffer_size_bytes"

    const val INCLUDE_FILE_TRACE = "include_file_trace"

    const val GO_MAX_MEMORY = "go_max_memory"

    // SAF tree URI (content://...) of the directory chosen by the user to store
    // memory-profile heap dumps. Empty when the user hasn't picked a location yet.
    const val MEMORY_PROFILE_DIR_URI = "memory_profile_dir_uri"

    // Tor bridge types
    const val BRIDGE_TYPE_NONE = "NONE"
    const val BRIDGE_TYPE_OBF4 = "OBF4"
    const val BRIDGE_TYPE_WEBTUNNEL = "WEBTUNNEL"
    const val BRIDGE_TYPE_SNOWFLAKE = "SNOWFLAKE"
    const val BRIDGE_TYPE_MEEK_LITE = "MEEK_LITE"
    const val BRIDGE_TYPE_CONJURE = "CONJURE"
    const val BRIDGE_TYPE_VANILLA = "VANILLA"
    const val BRIDGE_TYPE_CUSTOM = "CUSTOM"

    // Tor log levels
    const val LOG_LEVEL_DEBUG = 0
    const val LOG_LEVEL_INFO = 1
    const val LOG_LEVEL_NOTICE = 2
    const val LOG_LEVEL_WARN = 3
    const val LOG_LEVEL_ERR = 4
}
