using Microsoft.AspNetCore.Http;
using System.ComponentModel.DataAnnotations;

namespace AudioConverter.API.Models
{
    public class AudioTrimRequest
    {
        [Required]
        public IFormFile File { get; set; } = null!;

        [Required]
        [Range(0, double.MaxValue)]
        public double StartTime { get; set; }

        [Required]
        [Range(0, double.MaxValue)]
        public double EndTime { get; set; }

        public bool FadeIn { get; set; } = false;
        public bool FadeOut { get; set; } = false;
    }
}
