-- statistics_result table
CREATE TABLE IF NOT EXISTS `statistics_result` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `stat_type` varchar(20) NOT NULL COMMENT 'Statistics type: DAILY/WEEKLY/MONTHLY',
  `stat_date` date NOT NULL COMMENT 'Statistics date',
  `stat_data` json NOT NULL COMMENT 'Statistics payload',
  `summary` text COMMENT 'Summary text',
  `status` varchar(20) NOT NULL DEFAULT 'SUCCESS' COMMENT 'Task status: SUCCESS/FAILED',
  `error_msg` text COMMENT 'Error details',
  `created_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Creation time',
  `updated_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
  PRIMARY KEY (`id`),
  KEY `idx_stat_type_date` (`stat_type`, `stat_date` DESC),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Statistics results';

-- sample data (optional)
INSERT INTO `statistics_result` (`stat_type`, `stat_date`, `stat_data`, `summary`, `status`) VALUES
('DAILY', CURDATE(), JSON_OBJECT('borrowCount', 156, 'returnCount', 142, 'newUsers', 8, 'overdueCount', 12), 'Daily sample summary', 'SUCCESS'),
('WEEKLY', DATE_SUB(CURDATE(), INTERVAL WEEKDAY(CURDATE()) DAY), JSON_OBJECT('totalBorrow', 1024, 'totalReturn', 987, 'avgDailyBorrow', 146, 'popularCategory', 'Computer'), 'Weekly sample summary', 'SUCCESS'),
('MONTHLY', DATE_SUB(CURDATE(), INTERVAL DAYOFMONTH(CURDATE()) - 1 DAY), JSON_OBJECT('totalBorrow', 4521, 'totalFine', 125.50, 'activeUsers', 1234, 'newBooks', 45), 'Monthly sample summary', 'SUCCESS');
