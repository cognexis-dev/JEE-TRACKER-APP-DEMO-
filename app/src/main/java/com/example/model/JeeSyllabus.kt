package com.example.model

object JeeSyllabus {
    val physicsChapters = listOf(
        "Units & Measurements",
        "Kinematics",
        "Laws of Motion",
        "Work, Energy & Power",
        "Rotational Motion",
        "Gravitation",
        "Properties of Solids & Liquids",
        "Thermodynamics & Kinetic Theory",
        "Oscillations & Waves",
        "Electrostatics",
        "Current Electricity",
        "Moving Charges & Magnetism",
        "Electromagnetic Induction & AC",
        "Electromagnetic Waves",
        "Ray Optics & Optical Instruments",
        "Wave Optics",
        "Dual Nature of Radiation & Matter",
        "Atoms & Nuclei",
        "Semiconductor Electronics"
    )

    val chemistryChapters = listOf(
        "Some Basic Concepts of Chemistry",
        "Atomic Structure",
        "Chemical Bonding & Molecular Structure",
        "Chemical Thermodynamics",
        "Solutions",
        "Equilibrium",
        "Redox Reactions & Electrochemistry",
        "Chemical Kinetics",
        "Classification of Elements & Periodicity",
        "p-Block Elements",
        "d- and f-Block Elements",
        "Coordination Compounds",
        "Purification & Characterisation of Organic Compounds",
        "Some Basic Principles of Organic Chemistry",
        "Hydrocarbons",
        "Organic Compounds Containing Halogens",
        "Alcohols, Phenols & Ethers",
        "Aldehydes, Ketones & Carboxylic Acids",
        "Organic Compounds Containing Nitrogen",
        "Biomolecules"
    )

    val mathematicsChapters = listOf(
        "Sets, Relations & Functions",
        "Complex Numbers & Quadratic Equations",
        "Matrices & Determinants",
        "Permutations & Combinations",
        "Binomial Theorem",
        "Sequence & Series",
        "Limits, Continuity & Differentiability",
        "Applications of Derivatives",
        "Indefinite & Definite Integrals",
        "Applications of Integrals",
        "Differential Equations",
        "Straight Lines & Circles",
        "Conic Sections",
        "Three Dimensional Geometry",
        "Vector Algebra",
        "Statistics & Probability",
        "Trigonometry"
    )

    fun chaptersFor(subject: Subject): List<String> = when (subject) {
        Subject.PHYSICS -> physicsChapters
        Subject.CHEMISTRY -> chemistryChapters
        Subject.MATHEMATICS -> mathematicsChapters
    }

    fun chaptersForLabel(subjectLabel: String): List<String> = when {
        subjectLabel.equals("Physics", ignoreCase = true) -> physicsChapters
        subjectLabel.equals("Chemistry", ignoreCase = true) -> chemistryChapters
        subjectLabel.equals("Mathematics", ignoreCase = true) -> mathematicsChapters
        else -> physicsChapters + chemistryChapters + mathematicsChapters
    }
}
