package com.example.clinicai.domain;

/** Ordered from most to least severe (ordinal is used to keep the worst level seen in a turn). */
public enum Urgency { EMERGENCY, URGENT_TODAY, BOOK_APPOINTMENT, SELF_CARE_INFO }
