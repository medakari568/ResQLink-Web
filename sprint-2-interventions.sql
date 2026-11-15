-- phpMyAdmin SQL Dump
-- version 5.2.1
-- https://www.phpmyadmin.net/
--
-- Hôte : 127.0.0.1:3306
-- Généré le : dim. 15 nov. 2026 à 20:59
-- Version du serveur : 9.1.0
-- Version de PHP : 8.3.14

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Base de données : `resqlink_requests`
--

-- --------------------------------------------------------

--
-- Structure de la table `assistance_requests`
--

DROP TABLE IF EXISTS `assistance_requests`;
CREATE TABLE IF NOT EXISTS `assistance_requests` (
  `id` binary(16) NOT NULL,
  `category` enum('CLOTHING','GROCERIES','OTHER','TUTORING') NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(2000) NOT NULL,
  `location` varchar(255) NOT NULL,
  `preferred_date` date NOT NULL,
  `status` enum('ASSIGNED','CANCELLED','OPEN') NOT NULL,
  `title` varchar(150) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

--
-- Déchargement des données de la table `assistance_requests`
--

INSERT INTO `assistance_requests` (`id`, `category`, `created_at`, `description`, `location`, `preferred_date`, `status`, `title`) VALUES
(0x0a28dcfe42f948848fd6e465a2dc2ec3, 'CLOTHING', '2026-11-01 16:19:29.011954', 'I am looking for warm clothes such as jackets, sweaters, and trousers for the winter.', 'Birmingham, Edgbaston', '2026-11-10', 'ASSIGNED', 'Need warm clothes for winter'),
(0x28f555373ccb468cb4c318683a0e68ac, 'TUTORING', '2026-11-01 17:27:07.594886', 'Looking for help with basic algebra and equations.', 'Paris', '2026-12-27', 'OPEN', 'Math tutoring for a student'),
(0x2c77906b525b4d5f92e530d99e4043ea, 'CLOTHING', '2026-11-15 14:37:35.269065', 'Testing multiple volunteer offers', 'Jarzouna', '2026-11-18', 'ASSIGNED', 'Multiple volunteers test'),
(0x310983e0b4914e279fb5e1fb3d16cc55, 'GROCERIES', '2026-11-15 14:17:39.093259', 'in a need of groceries', 'Jarzouna', '2026-11-27', 'ASSIGNED', 'weekly groceries'),
(0x32b99574f879480197ad1d5de571a0f7, 'CLOTHING', '2026-11-06 09:30:07.098968', 'sdggfd', 'Bizerte', '2026-11-19', 'ASSIGNED', 'coats'),
(0x8f52bea26531427193fba82704d9e1fe, 'GROCERIES', '2026-11-01 15:43:16.766685', 'I need help buying groceries for this week.', 'London', '2026-12-09', 'CANCELLED', 'Groceries'),
(0x953c3fe3b1a94bb98c387d8f633dfa89, 'CLOTHING', '2026-11-06 09:25:18.262560', 'dqsdqsqd', 'Bizerte', '2026-11-10', 'CANCELLED', 'coats'),
(0x9559b2a68706483589891eb0f561cba7, 'TUTORING', '2026-11-07 14:09:54.049597', 'sssss', 'Bizerte', '2026-11-20', 'OPEN', 'sss'),
(0x9fed0fe44f094ba78d42042a96ad0523, 'OTHER', '2026-11-15 15:09:55.195168', 'testing withdrawal', 'London', '2026-11-29', 'ASSIGNED', 'Withdrawal Acceptance Test'),
(0xb52d20cfd536404a8ab4d0252d7c6167, 'TUTORING', '2026-11-01 16:18:07.712885', 'Looking for help with basic algebra and equations.', 'Paris', '2026-12-27', 'OPEN', 'Math tutoring for a student'),
(0xdfcc3766f15741668035c3acca22f439, 'GROCERIES', '2026-11-01 21:34:15.873026', 'in need of some essentials', 'Bizerte', '2026-11-19', 'OPEN', 'shopping'),
(0xe0663bf5d0624743976f63d1cbefe66d, 'OTHER', '2026-11-15 21:15:06.159639', 'I\'m moving to a new apartment and need assistance carrying some furniture and household items. I don\'t have enough people to help me move everything safely. Any volunteer willing to lend a hand would be greatly appreciated.', 'Bristol', '2026-11-25', 'ASSIGNED', 'Help moving furniture to a new apartment'),
(0xe3b99c919b1842a580f4bb2b1b7550ad, 'GROCERIES', '2026-11-15 14:05:57.725862', 'I need help with weekly groceries.', 'Zarzouna', '2026-11-19', 'CANCELLED', 'Sprint 1 Audit Test - Updated'),
(0xee1408b5444e4903b04d39debcae9517, 'TUTORING', '2026-11-15 14:57:10.811656', 'in need of  someone to help me finish my homework', 'London', '2026-11-25', 'CANCELLED', 'homework'),
(0xf2c46cbd82874a02a01c753751cd5dae, 'GROCERIES', '2026-11-15 15:50:36.457380', 'Testing the notif', 'Bizerte', '2026-11-27', 'OPEN', 'Groceries Test');

-- --------------------------------------------------------

--
-- Structure de la table `interventions`
--

DROP TABLE IF EXISTS `interventions`;
CREATE TABLE IF NOT EXISTS `interventions` (
  `id` binary(16) NOT NULL,
  `completed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `offer_id` binary(16) NOT NULL,
  `request_id` binary(16) NOT NULL,
  `started_at` datetime(6) DEFAULT NULL,
  `status` enum('COMPLETED','IN_PROGRESS','PENDING') NOT NULL,
  `volunteer_name` varchar(255) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

--
-- Déchargement des données de la table `interventions`
--

INSERT INTO `interventions` (`id`, `completed_at`, `created_at`, `offer_id`, `request_id`, `started_at`, `status`, `volunteer_name`) VALUES
(0x4a44e4bb3a8d4b5e8334dfffa1e30059, '2026-11-15 21:17:36.728560', '2026-11-15 21:15:38.792624', 0x18df7615f8fd41f19614fde3ec23152d, 0xe0663bf5d0624743976f63d1cbefe66d, '2026-11-15 21:17:11.031457', 'COMPLETED', 'Leon'),
(0xd23e1d5f5e674ab184324c230597803c, '2026-11-15 20:23:04.212047', '2026-11-15 20:17:14.487991', 0x1021fda78194472ca26e83bdc131c3de, 0x32b99574f879480197ad1d5de571a0f7, '2026-11-15 20:21:58.396468', 'COMPLETED', 'mahdi');

-- --------------------------------------------------------

--
-- Structure de la table `volunteer_offers`
--

DROP TABLE IF EXISTS `volunteer_offers`;
CREATE TABLE IF NOT EXISTS `volunteer_offers` (
  `id` binary(16) NOT NULL,
  `offered_at` datetime(6) DEFAULT NULL,
  `volunteer_name` varchar(255) DEFAULT NULL,
  `request_id` binary(16) NOT NULL,
  `status` enum('ACCEPTED','PENDING','REJECTED','WITHDRAWN') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK9fjxgm6vnhcetvfbro378vbgc` (`request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

--
-- Déchargement des données de la table `volunteer_offers`
--

INSERT INTO `volunteer_offers` (`id`, `offered_at`, `volunteer_name`, `request_id`, `status`) VALUES
(0x1021fda78194472ca26e83bdc131c3de, '2026-11-06 09:30:45.786648', 'mahdi', 0x32b99574f879480197ad1d5de571a0f7, 'ACCEPTED'),
(0x18df7615f8fd41f19614fde3ec23152d, '2026-11-15 21:15:29.693088', 'Leon', 0xe0663bf5d0624743976f63d1cbefe66d, 'ACCEPTED'),
(0x23a47a632b90499fa45f31d21a7c2b68, '2026-11-15 15:11:28.488818', 'v3', 0x9fed0fe44f094ba78d42042a96ad0523, 'REJECTED'),
(0x47eff10fbb3443f58c78a1c6fa6cb1ce, '2026-11-15 14:57:43.497925', 'Apla', 0xee1408b5444e4903b04d39debcae9517, 'WITHDRAWN'),
(0x5b414deb32b24a72bbf6832a754b4e7a, '2026-11-08 19:26:30.071526', 'aziz', 0x9559b2a68706483589891eb0f561cba7, 'PENDING'),
(0x69cbdce0a91f4b9fbf8493810d2a12ac, '2026-11-15 15:10:59.212690', 'v2', 0x9fed0fe44f094ba78d42042a96ad0523, 'ACCEPTED'),
(0x924bee03661a447ea0af58f86307aace, '2026-11-15 14:38:38.772540', 'Volunteer One', 0x2c77906b525b4d5f92e530d99e4043ea, 'REJECTED'),
(0x9c4b583652a04609ae390bcc0ba26a14, '2026-11-01 16:58:25.123394', 'Mahdi', 0x0a28dcfe42f948848fd6e465a2dc2ec3, 'ACCEPTED'),
(0xa4b76e92be3b42d1852555a07c6ff9f5, '2026-11-06 09:25:47.859953', 'mohsen', 0x953c3fe3b1a94bb98c387d8f633dfa89, 'PENDING'),
(0xad78dd1d48b849c694376201e202c81d, '2026-11-15 14:40:29.909441', 'volunteer 2', 0x2c77906b525b4d5f92e530d99e4043ea, 'ACCEPTED'),
(0xae83d8481c5146eabebd7d584df51d2b, '2026-11-01 17:01:01.397533', 'Mohsen', 0x0a28dcfe42f948848fd6e465a2dc2ec3, 'REJECTED'),
(0xb8c5f4dcf844499bb788218b232f48c1, '2026-11-15 15:10:29.015443', 'v1', 0x9fed0fe44f094ba78d42042a96ad0523, 'WITHDRAWN'),
(0xcbe5882941804388a0f67ded0601964a, '2026-11-01 21:37:30.893021', 'Mahdi', 0xdfcc3766f15741668035c3acca22f439, 'PENDING'),
(0xddcd7d23a2694087888fbdb3871ef545, '2026-11-15 14:19:48.483636', 'Mahdi Test', 0x310983e0b4914e279fb5e1fb3d16cc55, 'ACCEPTED');

--
-- Contraintes pour les tables déchargées
--

--
-- Contraintes pour la table `volunteer_offers`
--
ALTER TABLE `volunteer_offers`
  ADD CONSTRAINT `FK9fjxgm6vnhcetvfbro378vbgc` FOREIGN KEY (`request_id`) REFERENCES `assistance_requests` (`id`);
COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
