
from __future__ import annotations

import re
from typing import Any


def split_into_sentences(text: str) -> list[str]:
    """Split a transcript into readable sentence units."""
    text = re.sub(r"\s+", " ", text).strip()

    if not text:
        return []

    parts = re.split(r"(?<=[.!?।])\s+", text)
    return [part.strip() for part in parts if part.strip()]


def estimate_duration(text: str) -> float:
    """Estimate narration duration using an average speaking rate."""
    words = len(text.split())
    return round(max(3, words / 2.5), 2)


def classify_scene(text: str) -> str:
    """Assign a basic visual category from narration keywords."""
    value = text.lower()

    categories = {
        "space": ["space", "planet", "universe", "star", "galaxy"],
        "technology": ["ai", "computer", "technology", "robot", "digital"],
        "nature": ["tree", "forest", "river", "ocean", "nature"],
        "history": ["history", "king", "war", "ancient", "civilization"],
        "science": ["science", "energy", "atom", "experiment", "discovery"],
    }

    for category, keywords in categories.items():
        if any(word in value for word in keywords):
            return category

    return "general"


def build_visual_prompt(text: str, category: str) -> str:
    return (
        f"Create a professional cinematic visual representing: {text}. "
        f"Category: {category}. "
        "High-quality composition, dramatic lighting, clear subject, "
        "professional color grading, no random text or watermark."
    )


def build_motion_plan(category: str) -> dict[str, Any]:
    """Provide safe, non-technical animation directions for the editor."""
    plans = {
        "space": {
            "2d": "Animated stars, glowing labels and subtle parallax.",
            "3d": "Slow camera orbit with layered planetary depth.",
        },
        "technology": {
            "2d": "Kinetic typography, animated icons and data callouts.",
            "3d": "Depth-based interface elements and camera movement.",
        },
        "nature": {
            "2d": "Animated location labels and soft graphic transitions.",
            "3d": "Layered environmental depth and gentle camera movement.",
        },
        "history": {
            "2d": "Animated timeline, dates and map callouts.",
            "3d": "Layered historical scene with cinematic camera movement.",
        },
        "science": {
            "2d": "Animated diagrams, labels and infographic elements.",
            "3d": "Three-dimensional scientific models and depth animation.",
        },
        "general": {
            "2d": "Kinetic typography, animated shapes and callouts.",
            "3d": "Layered 3D typography and smooth camera movement.",
        },
    }

    return plans.get(category, plans["general"])


def build_storyboard(
    transcript: str,
    target_duration: float | None = None,
) -> dict[str, Any]:

    sentences = split_into_sentences(transcript)

    if not sentences:
        raise ValueError("Transcript is empty.")

    scenes = []
    current_time = 0.0

    for index, sentence in enumerate(sentences, start=1):
        category = classify_scene(sentence)
        duration = estimate_duration(sentence)
        motion = build_motion_plan(category)

        scene = {
            "scene_number": index,
            "start": round(current_time, 2),
            "duration": duration,
            "end": round(current_time + duration, 2),
            "narration": sentence,
            "category": category,
            "visual_prompt": build_visual_prompt(sentence, category),
            "motion_graphics": motion,
            "transition": "smooth cinematic transition",
        }

        scenes.append(scene)
        current_time += duration

    return {
        "total_scenes": len(scenes),
        "estimated_duration": round(current_time, 2),
        "target_duration": target_duration,
        "scenes": scenes,
    }
